package com.kdvc.mobile.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kdvc.mobile.domain.model.Role
import com.kdvc.mobile.domain.model.User
import com.kdvc.mobile.ui.professor.LiveSessionScreen
import com.kdvc.mobile.ui.professor.ProfessorClassDetailsScreen
import com.kdvc.mobile.ui.professor.ProfessorHomeScreen
import com.kdvc.mobile.ui.student.StudentClassDetailsScreen
import com.kdvc.mobile.ui.student.StudentHomeScreen

object Routes {
    const val STUDENT_HOME = "student_home"
    const val STUDENT_CLASS = "student_class/{courseId}"
    const val PROFESSOR_HOME = "professor_home"
    const val PROFESSOR_CLASS = "professor_class/{courseId}"
    const val PROFESSOR_LIVE = "professor_live"

    fun studentClass(courseId: String) = "student_class/$courseId"
    fun professorClass(courseId: String) = "professor_class/$courseId"
}

@Composable
fun KdvcNavHost(
    user: User,
    onProfileUpdated: (User) -> Unit,
    onLogout: () -> Unit,
) {
    val navController = rememberNavController()
    val startDestination = when (user.role) {
        Role.TEACHER -> Routes.PROFESSOR_HOME
        Role.STUDENT -> Routes.STUDENT_HOME
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable(Routes.STUDENT_HOME) {
            StudentHomeScreen(
                onOpenCourse = { courseId -> navController.navigate(Routes.studentClass(courseId)) },
                onProfileUpdated = onProfileUpdated,
                onLogout = onLogout,
                sessionUser = user,
            )
        }
        composable(
            route = Routes.STUDENT_CLASS,
            arguments = listOf(navArgument("courseId") { type = NavType.StringType }),
        ) { entry ->
            val courseId = entry.arguments?.getString("courseId") ?: return@composable
            StudentClassDetailsScreen(
                courseId = courseId,
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.PROFESSOR_HOME) {
            ProfessorHomeScreen(
                onOpenCourse = { courseId -> navController.navigate(Routes.professorClass(courseId)) },
                onOpenLiveSession = { navController.navigate(Routes.PROFESSOR_LIVE) { launchSingleTop = true } },
                onProfileUpdated = onProfileUpdated,
                onLogout = onLogout,
                sessionUser = user,
            )
        }
        composable(
            route = Routes.PROFESSOR_CLASS,
            arguments = listOf(navArgument("courseId") { type = NavType.StringType }),
        ) { entry ->
            val courseId = entry.arguments?.getString("courseId") ?: return@composable
            ProfessorClassDetailsScreen(
                courseId = courseId,
                onBack = { navController.popBackStack() },
                onOpenLiveSession = { navController.navigate(Routes.PROFESSOR_LIVE) { launchSingleTop = true } },
            )
        }
        composable(Routes.PROFESSOR_LIVE) { entry ->
            LiveSessionScreen(
                onClose = {
                    // Only pop if this screen is still on top (it may close itself when the session ends).
                    if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack()
                },
            )
        }
    }
}
