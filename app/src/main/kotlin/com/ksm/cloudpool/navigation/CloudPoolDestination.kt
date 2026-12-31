package com.ksm.cloudpool.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

@Serializable
data object LoginRoute

@Serializable
data object HomeRoute

@Serializable
data object GalleryRoute

@Serializable
data object FilesRoute

@Serializable
data object BackupRoute

@Serializable
data object BackupFoldersRoute

@Serializable
data object FreeUpSpaceRoute

@Serializable
data object CleanerRoute

@Serializable
data object VaultRoute

@Serializable
data object TransfersRoute

@Serializable
data object DrivesRoute

@Serializable
data object SettingsRoute

@Serializable
data object GlobalSearchRoute

@Serializable
data object LargeFilesRoute

@Serializable
data object BackupHealthRoute

@Serializable
data class PlayerRoute(
    val title: String,
    val mimeType: String,
    val isLocal: Boolean = false,
    val localUri: String? = null,
    val accountEmail: String? = null,
    val fileId: String? = null,
    val accountLabelOverride: String? = null,
)

enum class TopLevelDestination(
    val route: Any,
    val label: String,
    val icon: ImageVector,
) {
    HOME(HomeRoute, "Home", Icons.Rounded.Home),
    GALLERY(GalleryRoute, "Gallery", Icons.Rounded.PhotoLibrary),
    FILES(FilesRoute, "Files", Icons.Rounded.Folder),
    DRIVES(DrivesRoute, "Drives", Icons.Rounded.CloudQueue),
    SETTINGS(SettingsRoute, "Settings", Icons.Rounded.Settings),
}
