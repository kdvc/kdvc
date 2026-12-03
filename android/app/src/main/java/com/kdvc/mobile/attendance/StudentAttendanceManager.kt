package com.kdvc.mobile.attendance

import com.kdvc.mobile.ble.BleScanner
import com.kdvc.mobile.ble.BluetoothController
import com.kdvc.mobile.ble.ScanFailedException
import com.kdvc.mobile.data.remote.ApiException
import com.kdvc.mobile.data.repository.ClassRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveClass(
    val classId: String,
    val courseId: String,
    val topic: String,
    val beaconId: Int,
)

sealed interface ScanStatus {
    data object Off : ScanStatus
    data object Scanning : ScanStatus
    data class Failed(val errorCode: Int) : ScanStatus
}

/**
 * Listens for teacher beacons while the student's home screen is visible and
 * keeps the freshest token per beacon, so "Marcar presença" always sends a
 * token the server will accept.
 */
@Singleton
class StudentAttendanceManager @Inject constructor(
    private val scanner: BleScanner,
    private val bluetooth: BluetoothController,
    private val classRepository: ClassRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()

    /** Active classes keyed by courseId. */
    private val _activeClasses = MutableStateFlow<Map<String, ActiveClass>>(emptyMap())
    val activeClasses: StateFlow<Map<String, ActiveClass>> = _activeClasses.asStateFlow()

    /** CourseIds where the student is already present in the active class. */
    private val _registeredIds = MutableStateFlow<Set<String>>(emptySet())
    val registeredIds: StateFlow<Set<String>> = _registeredIds.asStateFlow()

    /** CourseIds where the teacher removed the student and blocked new registrations. */
    private val _blockedIds = MutableStateFlow<Set<String>>(emptySet())
    val blockedIds: StateFlow<Set<String>> = _blockedIds.asStateFlow()

    private val _status = MutableStateFlow<ScanStatus>(ScanStatus.Off)
    val status: StateFlow<ScanStatus> = _status.asStateFlow()

    private val latestToken = mutableMapOf<Int, String>()
    private val lastSeen = mutableMapOf<Int, Long>()
    private val resolved = mutableMapOf<Int, ActiveClass>()
    private val ignoredUntil = mutableMapOf<Int, Long>()
    private val resolving = mutableSetOf<Int>()

    private var scanJob: Job? = null
    private var sweepJob: Job? = null
    private var statusJob: Job? = null

    fun start() {
        if (scanJob?.isActive == true) return
        scanJob = scope.launch {
            bluetooth.enabled.collectLatest { enabled ->
                if (!enabled) {
                    _status.value = ScanStatus.Off
                    return@collectLatest
                }
                var backoffMs = MIN_BACKOFF_MS
                while (isActive) {
                    try {
                        _status.value = ScanStatus.Scanning
                        // Android silently downgrades scans older than 30 min; restart before that.
                        withTimeoutOrNull(SCAN_RESTART_MS) {
                            scanner.scan(lowLatency = true).collect { sighting ->
                                backoffMs = MIN_BACKOFF_MS
                                onSighting(sighting.frame.beaconId, sighting.frame.tokenHex, sighting.seenAt)
                            }
                        }
                    } catch (e: ScanFailedException) {
                        _status.value = ScanStatus.Failed(e.errorCode)
                        // Android allows ~5 scan starts per 30s; back off so we never get blocked.
                        delay(backoffMs)
                        backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                    }
                }
            }
        }
        if (sweepJob?.isActive != true) {
            sweepJob = scope.launch {
                while (isActive) {
                    delay(SWEEP_INTERVAL_MS)
                    sweep()
                }
            }
        }
        if (statusJob?.isActive != true) {
            // The teacher can remove (and block) a student at any time; keep the status fresh.
            statusJob = scope.launch {
                while (isActive) {
                    delay(STATUS_REFRESH_MS)
                    refreshStatus()
                }
            }
        }
    }

    /** Stops scanning (app in background). Resolved classes are kept for a quick resume. */
    fun stop() {
        scanJob?.cancel()
        scanJob = null
        sweepJob?.cancel()
        sweepJob = null
        statusJob?.cancel()
        statusJob = null
        _status.value = ScanStatus.Off
    }

    /** Clears everything, e.g. on logout. */
    fun reset() {
        stop()
        scope.launch {
            lock.withLock {
                latestToken.clear()
                lastSeen.clear()
                resolved.clear()
                ignoredUntil.clear()
            }
            _activeClasses.value = emptyMap()
            _registeredIds.value = emptySet()
            _blockedIds.value = emptySet()
        }
    }

    private suspend fun onSighting(beaconId: Int, tokenHex: String, seenAt: Long) {
        val needsResolve = lock.withLock {
            if ((ignoredUntil[beaconId] ?: 0) > seenAt) return
            latestToken[beaconId] = tokenHex
            lastSeen[beaconId] = seenAt
            val known = resolved[beaconId]
            if (known != null) {
                publish(known)
                false
            } else {
                resolving.add(beaconId)
            }
        }
        if (needsResolve) scope.launch { resolve(beaconId) }
    }

    private suspend fun resolve(beaconId: Int) {
        try {
            val result = classRepository.resolveBeacon(beaconId)
            val active = ActiveClass(
                classId = result.classId,
                courseId = result.courseId,
                topic = result.topic.ifBlank { "Aula" },
                beaconId = beaconId,
            )
            lock.withLock { resolved[beaconId] = active }
            publish(active)
            val courseId = active.courseId
            _registeredIds.update { if (result.registered) it + courseId else it - courseId }
            _blockedIds.update { if (result.blocked) it + courseId else it - courseId }
        } catch (e: ApiException) {
            // 404: session closed / unknown beacon. 403: not enrolled. Stop asking for a while.
            val ignoreMs = if (e.code == 403) NOT_ENROLLED_IGNORE_MS else UNKNOWN_IGNORE_MS
            val dropped = lock.withLock {
                ignoredUntil[beaconId] = System.currentTimeMillis() + ignoreMs
                resolved.remove(beaconId)
            }
            if (dropped != null) _activeClasses.update { it - dropped.courseId }
        } catch (_: Exception) {
            // Network hiccup: the next sighting retries.
        } finally {
            lock.withLock { resolving.remove(beaconId) }
        }
    }

    /** Re-asks the server about every active class (registered / blocked / still open). */
    private suspend fun refreshStatus() {
        val beaconIds = lock.withLock {
            _activeClasses.value.values.map { it.beaconId }.filter { resolving.add(it) }
        }
        beaconIds.forEach { resolve(it) }
    }

    private fun publish(active: ActiveClass) {
        if (_activeClasses.value[active.courseId] == active) return
        _activeClasses.update { it + (active.courseId to active) }
    }

    private suspend fun sweep() {
        val now = System.currentTimeMillis()
        val expired = lock.withLock {
            _activeClasses.value.filterValues { now - (lastSeen[it.beaconId] ?: 0) > TTL_MS }
        }
        if (expired.isNotEmpty()) _activeClasses.update { it - expired.keys }
    }

    /** Registers presence in the active class of [courseId] using the freshest token. */
    suspend fun registerPresence(courseId: String) {
        val active = _activeClasses.value[courseId]
            ?: throw IllegalStateException("Nenhuma aula ativa por perto")
        val token = lock.withLock { latestToken[active.beaconId] }
            ?: throw IllegalStateException("Aproxime-se do professor e tente novamente")
        try {
            classRepository.registerWithToken(active.classId, token)
        } catch (e: ApiException) {
            if (e.code != 400) throw e // 400 = already registered
        }
        _registeredIds.update { it + courseId }
    }

    /** Fallback for phones that can't hear the beacon: the 6-digit code shown in class. */
    suspend fun registerByCode(code: String): String {
        val attendance = classRepository.registerWithCode(code)
        _activeClasses.value.values.firstOrNull { it.classId == attendance.classId }?.let { active ->
            _registeredIds.update { it + active.courseId }
        }
        return attendance.classId
    }

    companion object {
        const val TTL_MS = 10_000L
        const val SWEEP_INTERVAL_MS = 2_000L
        const val STATUS_REFRESH_MS = 5_000L
        const val MIN_BACKOFF_MS = 6_000L
        const val MAX_BACKOFF_MS = 60_000L
        const val SCAN_RESTART_MS = 25 * 60_000L
        const val UNKNOWN_IGNORE_MS = 30_000L
        const val NOT_ENROLLED_IGNORE_MS = 5 * 60_000L
    }
}
