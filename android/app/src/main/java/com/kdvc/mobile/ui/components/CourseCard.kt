package com.kdvc.mobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kdvc.mobile.domain.model.Course
import com.kdvc.mobile.ui.theme.Spacing
import com.kdvc.mobile.util.DAY_NAMES_PT

/** One compact, tappable row per course. Actions live on the course screen. */
@Composable
fun CourseCard(
    course: Course,
    subtitle: String? = null,
    onClick: () -> Unit,
    badge: (@Composable () -> Unit)? = null,
) {
    val schedule = remember(course.schedules) {
        course.schedules.joinToString(" · ") { s ->
            "${DAY_NAMES_PT[s.dayOfWeek % 7]} ${s.startTime}"
        }
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(Spacing.l),
        ) {
            Avatar(name = course.name, picture = course.picture, size = 44.dp)
            Spacer(modifier = Modifier.width(Spacing.m))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = course.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val secondLine = subtitle ?: schedule.ifBlank { null }
                secondLine?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (badge != null) {
                Spacer(modifier = Modifier.width(Spacing.s))
                badge()
            }
        }
    }
}

@Composable
fun Chip(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: (@Composable () -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            icon?.invoke()
            Text(text = text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Small icon sized for [Chip]. */
@Composable
fun ChipIcon(imageVector: androidx.compose.ui.graphics.vector.ImageVector) {
    Icon(imageVector, contentDescription = null, modifier = Modifier.size(14.dp))
}
