package com.kdvc.mobile.attendance

import android.content.Context
import android.util.Base64
import com.kdvc.mobile.ble.AdvertiseState
import com.kdvc.mobile.ble.BleAdvertiser
import com.kdvc.mobile.ble.BleProtocol
import com.kdvc.mobile.ble.BluetoothController
import com.kdvc.mobile.data.repository.ClassRepository
import com.kdvc.mobile.domain.model.ClassSession
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class TeacherSession(
    val courseId: String,
    val classSession: ClassSession,
)

/** The rotating code shown on screen, and when it changes. */
data class SessionCode(
    val code: String,
    val slotEndsAt: Long,
)

@Singleton
class TeacherSessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val classRepository: ClassRepository,
    private val advertiser: BleAdvertiser,
    private val bluetooth: BluetoothController,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _session = MutableStateFlow<TeacherSession?>(null)
    val session: StateFlow<TeacherSession?> = _session.asStateFlow()

    /**
     * Live attendance. Polled from the server only while something collects it
     * (the live session screen), so a backgrounded app doesn't hit the API.
     */
    private val _liveClass = MutableStateFlow<ClassSession?>(null)
    val liveClass: StateFlow<ClassSession?> = _liveClass.asStateFlow()

    /** Last known present count, for the notification (does not trigger polling). */
    private val _presentCount = MutableStateFlow(0)
    val presentCount: StateFlow<Int> = _presentCount.asStateFlow()

    private val _code = MutableStateFlow<SessionCode?>(null)
    val code: StateFlow<SessionCode?> = _code.asStateFlow()

    val advertiseState: StateFlow<AdvertiseState> = advertiser.state

    private var sessionJob: Job? = null

    suspend fun startNewClass(courseId: String, topic: String): ClassSession {
        val created = classRepository.createClass(courseId = courseId, topic = topic)
        open(created)
        return created
    }

    suspend fun reopenClass(classId: String): ClassSession {
        val klass = classRepository.getClass(classId)
        open(klass)
        return klass
    }

    private suspend fun open(classSession: ClassSession) {
        _session.value?.let { if (it.classSession.id != classSession.id) stopSession() }
        val config = classRepository.startSession(classSession.id)
        val secret = Base64.decode(config.secret, Base64.DEFAULT)
        // Tokens must follow the server's clock, not the phone's.
        val clockOffset = config.serverTime - System.currentTimeMillis()

        _session.value = TeacherSession(classSession.courseId, classSession)
        _liveClass.value = classSession
        _presentCount.value = classSession.attendances.size

        sessionJob?.cancel()
        sessionJob = scope.launch {
            launch { rotateTokens(config.beaconId, secret, clockOffset) }
            launch { pollWhileWatched(classSession.id) }
        }
        AttendanceService.start(context)
    }

    private suspend fun rotateTokens(beaconId: Int, secret: ByteArray, clockOffset: Long) {
        fun now() = System.currentTimeMillis() + clockOffset
        fun frame(): ByteArray {
            val token = BleProtocol.token(secret, BleProtocol.slotAt(now()))
            _code.value = SessionCode(
                code = BleProtocol.code(token),
                slotEndsAt = System.currentTimeMillis() + BleProtocol.millisUntilNextSlot(now()),
            )
            return BleProtocol.encode(beaconId, token)
        }

        coroutineScope {
            // (Re)start broadcasting whenever Bluetooth comes on during the session.
            launch {
                bluetooth.enabled.collectLatest { enabled ->
                    if (enabled) advertiser.start(frame()) else advertiser.stop()
                }
            }
            while (true) {
                delay(BleProtocol.millisUntilNextSlot(now()) + SLOT_EDGE_MARGIN_MS)
                val next = frame()
                if (bluetooth.isEnabled()) advertiser.update(next)
            }
        }
    }

    private suspend fun pollWhileWatched(classId: String) {
        _liveClass.subscriptionCount
            .map { it > 0 }
            .distinctUntilChanged()
            .collectLatest { watched ->
                while (watched) {
                    refreshLive(classId)
                    delay(POLL_INTERVAL_MS)
                }
            }
    }

    private suspend fun refreshLive(classId: String) {
        try {
            setLive(classRepository.getClass(classId))
        } catch (_: Exception) {
        }
    }

    private fun setLive(klass: ClassSession) {
        _liveClass.value = klass
        _presentCount.value = klass.attendances.size
    }

    fun stopSession() {
        val current = _session.value ?: return
        sessionJob?.cancel()
        sessionJob = null
        advertiser.stop()
        _session.value = null
        _liveClass.value = null
        _code.value = null
        _presentCount.value = 0
        AttendanceService.stop(context)
        scope.launch {
            runCatching { classRepository.stopSession(current.classSession.id) }
        }
    }

    suspend fun updateTopic(topic: String) {
        val current = _session.value ?: return
        val updated = classRepository.updateClass(current.classSession.id, topic = topic, date = null)
        _session.update { it?.copy(classSession = updated) }
        setLive(updated)
    }

    suspend fun markPresent(studentId: String) {
        val classId = _session.value?.classSession?.id ?: return
        setLive(classRepository.registerAttendance(classId, studentId))
    }

    suspend fun removeAttendance(studentId: String, block: Boolean) {
        val classId = _session.value?.classSession?.id ?: return
        setLive(classRepository.removeAttendance(classId, studentId, block))
    }

    companion object {
        const val POLL_INTERVAL_MS = 5_000L

        // Rotate just after the boundary so both clocks agree on the new slot.
        private const val SLOT_EDGE_MARGIN_MS = 50L
    }
}
