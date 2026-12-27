package androidx.compose.material.icons.outlined

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private fun buildOutlinedIcon(name: String, pathData: String): ImageVector =
    ImageVector.Builder(
        name = "Outlined.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()

val Icons.Outlined.AccountBalance: ImageVector by lazy {
    buildOutlinedIcon(
        "AccountBalance",
        "M6.5,10h-2v7h2v-7zM12.5,10h-2v7h2v-7zM21,19H2v2h19v-2zM18.5,10h-2v7h2v-7zM11.5,3.26L16.71,6H6.29l5.21,-2.74zM11.5,1L2,6v2h19V6l-9.5,-5z"
    )
}

val Icons.Outlined.AccountBalanceWallet: ImageVector by lazy {
    buildOutlinedIcon(
        "AccountBalanceWallet",
        "M21,7.28V5c0,-1.1 -0.9,-2 -2,-2H5c-1.11,0 -2,0.9 -2,2v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2v-2.28c0.59,-0.35 1,-0.98 1,-1.72V9c0,-0.74 -0.41,-1.37 -1,-1.72zM20,9v6h-7V9h7zM5,19V5h14v2h-6c-1.1,0 -2,0.9 -2,2v6c0,1.1 0.9,2 2,2h6v2H5zM16,12m-1.5,0a1.5,1.5 0,1 1,3 0a1.5,1.5 0,1 1,-3 0"
    )
}

val Icons.Outlined.AlternateEmail: ImageVector by lazy {
    buildOutlinedIcon(
        "AlternateEmail",
        "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10h5v-2h-5c-4.34,0 -8,-3.66 -8,-8s3.66,-8 8,-8 8,3.66 8,8v1.43c0,0.79 -0.71,1.57 -1.5,1.57s-1.5,-0.78 -1.5,-1.57V12c0,-2.76 -2.24,-5 -5,-5s-5,2.24 -5,5 2.24,5 5,5c1.38,0 2.64,-0.56 3.54,-1.47 0.65,0.89 1.77,1.47 2.96,1.47 1.97,0 3.5,-1.6 3.5,-3.57V12c0,-5.52 -4.48,-10 -10,-10zM12,15c-1.66,0 -3,-1.34 -3,-3s1.34,-3 3,-3 3,1.34 3,3 -1.34,3 -3,3z"
    )
}

val Icons.Outlined.Analytics: ImageVector by lazy {
    buildOutlinedIcon(
        "Analytics",
        "M19,3H5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2zM19,19H5V5h14v14zM7,12h2v5H7zM15,7h2v10h-2zM11,14h2v3h-2zM11,10h2v2h-2z"
    )
}

val Icons.Outlined.AutoAwesome: ImageVector by lazy {
    buildOutlinedIcon(
        "AutoAwesome",
        "M19,9l1.25,-2.75L23,5l-2.75,-1.25L19,1l-1.25,2.75L15,5l2.75,1.25L19,9zM19,15l-1.25,2.75L15,19l2.75,1.25L19,23l1.25,-2.75L23,19l-2.75,-1.25L19,15zM11.5,9.5L9,4 6.5,9.5 1,12l5.5,2.5L9,20l2.5,-5.5L17,12l-5.5,-2.5zM9.99,12.99L9,15.17l-0.99,-2.18L5.83,12l2.18,-0.99L9,8.83l0.99,2.18L12.17,12l-2.18,0.99z"
    )
}

val Icons.Outlined.Badge: ImageVector by lazy {
    buildOutlinedIcon(
        "Badge",
        "M14,12h4v1.5h-4zM14,15h4v1.5h-4zM20,7h-5V4c0,-1.1 -0.9,-2 -2,-2h-2c-1.1,0 -2,0.9 -2,2v3H4c-1.1,0 -2,0.9 -2,2v11c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V9c0,-1.1 -0.9,-2 -2,-2zM11,7V4h2v5h-2V7zM20,20H4V9h5c0,1.1 0.9,2 2,2h2c1.1,0 2,-0.9 2,-2h5v11zM9,13.5m-1.5,0a1.5,1.5 0,1 1,3 0a1.5,1.5 0,1 1,-3 0M11.08,16.18C10.44,15.9 9.74,15.75 9,15.75s-1.44,0.15 -2.08,0.43C6.36,16.42 6,16.96 6,17.57V18h6v-0.43c0,-0.61 -0.36,-1.15 -0.92,-1.39z"
    )
}

val Icons.Outlined.Block: ImageVector by lazy {
    buildOutlinedIcon(
        "Block",
        "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM4,12c0,-4.42 3.58,-8 8,-8 1.85,0 3.55,0.63 4.9,1.69L5.69,16.9C4.63,15.55 4,13.85 4,12zM12,20c-1.85,0 -3.55,-0.63 -4.9,-1.69L18.31,7.1C19.37,8.45 20,10.15 20,12c0,4.42 -3.58,8 -8,8z"
    )
}

val Icons.Outlined.Bolt: ImageVector by lazy {
    buildOutlinedIcon(
        "Bolt",
        "M11,21h-1l1,-7H7.5c-0.88,0 -0.33,-0.75 -0.31,-0.78C8.48,10.94 10.42,7.54 13.01,3h1l-1,7h3.51c0.4,0 0.62,0.19 0.4,0.66C12.97,17.55 11,21 11,21z"
    )
}

val Icons.Outlined.BookmarkAdd: ImageVector by lazy {
    buildOutlinedIcon(
        "BookmarkAdd",
        "M17,11v6.97l-5,-2.14 -5,2.14V5h6V3H7C5.9,3 5,3.9 5,5v16l7,-3 7,3V11H17zM21,7h-2v2h-2V7h-2V5h2V3h2v2h2V7z"
    )
}

val Icons.Outlined.Cake: ImageVector by lazy {
    buildOutlinedIcon(
        "Cake",
        "M12,6c1.11,0 2,-0.9 2,-2 0,-0.38 -0.1,-0.73 -0.29,-1.03L12,0l-1.71,2.97c-0.19,0.3 -0.29,0.65 -0.29,1.03 0,1.1 0.9,2 2,2zM18,9h-5V7h-2v2H6c-1.66,0 -3,1.34 -3,3v9c0,0.55 0.45,1 1,1h16c0.55,0 1,-0.45 1,-1v-9c0,-1.66 -1.34,-3 -3,-3zM19,20H5v-3c0.9,-0.01 1.76,-0.37 2.4,-1.01l1.09,-1.07 1.07,1.07c1.31,1.31 3.59,1.3 4.89,0l1.08,-1.07 1.07,1.07c0.64,0.64 1.5,1 2.4,1.01v3zM19,15.5c-0.51,-0.01 -0.99,-0.2 -1.35,-0.57l-2.13,-2.13 -2.14,2.13c-0.74,0.74 -2.03,0.74 -2.77,0L8.48,12.8l-2.14,2.13c-0.35,0.36 -0.83,0.56 -1.34,0.57V12c0,-0.55 0.45,-1 1,-1h12c0.55,0 1,0.45 1,1v3.5z"
    )
}

val Icons.Outlined.CardGiftcard: ImageVector by lazy {
    buildOutlinedIcon(
        "CardGiftcard",
        "M20,6h-2.18c0.11,-0.31 0.18,-0.65 0.18,-1 0,-1.66 -1.34,-3 -3,-3 -1.05,0 -1.96,0.54 -2.5,1.35l-0.5,0.67 -0.5,-0.68C10.96,2.54 10.05,2 9,2 7.34,2 6,3.34 6,5c0,0.35 0.07,0.69 0.18,1H4c-1.11,0 -1.99,0.89 -1.99,2L2,19c0,1.11 0.89,2 2,2h16c1.11,0 2,-0.89 2,-2V8c0,-1.11 -0.89,-2 -2,-2zM15,4c0.55,0 1,0.45 1,1s-0.45,1 -1,1 -1,-0.45 -1,-1 0.45,-1 1,-1zM9,4c0.55,0 1,0.45 1,1s-0.45,1 -1,1 -1,-0.45 -1,-1 0.45,-1 1,-1zM20,19H4v-2h16v2zM20,14H4V8h5.08L7,10.83 8.62,12 11,8.76l1,-1.36 1,1.36L15.38,12 17,10.83 14.92,8H20v6z"
    )
}

val Icons.Outlined.CloudDone: ImageVector by lazy {
    buildOutlinedIcon(
        "CloudDone",
        "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96zM19,18H6c-2.21,0 -4,-1.79 -4,-4 0,-2.05 1.53,-3.76 3.56,-3.97l1.07,-0.11 0.5,-0.95C8.08,7.14 9.94,6 12,6c2.62,0 4.88,1.86 5.39,4.43l0.3,1.5 1.53,0.11c1.56,0.1 2.78,1.41 2.78,2.96 0,1.65 -1.35,3 -3,3zM10,14.18l-2.09,-2.09L6.5,13.5 10,17l6.01,-6.01 -1.41,-1.41z"
    )
}

val Icons.Outlined.CloudDownload: ImageVector by lazy {
    buildOutlinedIcon(
        "CloudDownload",
        "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96zM19,18H6c-2.21,0 -4,-1.79 -4,-4 0,-2.05 1.53,-3.76 3.56,-3.97l1.07,-0.11 0.5,-0.95C8.08,7.14 9.94,6 12,6c2.62,0 4.88,1.86 5.39,4.43l0.3,1.5 1.53,0.11c1.56,0.1 2.78,1.41 2.78,2.96 0,1.65 -1.35,3 -3,3zM13.45,10h-2.9v3H8l4,4 4,-4h-2.55z"
    )
}

val Icons.Outlined.CloudOff: ImageVector by lazy {
    buildOutlinedIcon(
        "CloudOff",
        "M24,15c0,-2.64 -2.05,-4.78 -4.65,-4.96C18.67,6.59 15.64,4 12,4c-1.33,0 -2.57,0.36 -3.65,0.97l1.49,1.49C10.51,6.17 11.23,6 12,6c3.04,0 5.5,2.46 5.5,5.5v0.5H19c1.66,0 3,1.34 3,3 0,0.99 -0.48,1.85 -1.21,2.4l1.41,1.41c1.09,-0.92 1.8,-2.27 1.8,-3.81zM4.41,3.86L3,5.27l2.77,2.77h-0.42C2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h11.73l2,2 1.41,-1.41L4.41,3.86zM6,18c-2.21,0 -4,-1.79 -4,-4s1.79,-4 4,-4h1.73l8,8H6z"
    )
}

val Icons.Outlined.CloudSync: ImageVector by lazy {
    buildOutlinedIcon(
        "CloudSync",
        "M21.5,14.98c-0.02,0 -0.03,0 -0.05,0.01C21.2,13.3 19.76,12 18,12c-1.4,0 -2.6,0.83 -3.16,2.02C13.26,14.1 12,15.4 12,17c0,1.66 1.34,3 3,3l6.5,-0.02c1.38,0 2.5,-1.12 2.5,-2.5S22.88,14.98 21.5,14.98zM10,4.26v2.09C7.67,7.18 6,9.39 6,12c0,1.77 0.78,3.34 2,4.44V14h2v6H4v-2h2.73C5.06,16.54 4,14.4 4,12c0,-3.73 2.55,-6.85 6,-7.74zM20,4h-6v6h2V7.56c1.22,1.1 2,2.67 2,4.44h2c0,-2.4 -1.06,-4.54 -2.73,-6H20V4z"
    )
}

val Icons.Outlined.ContentCopy: ImageVector by lazy {
    buildOutlinedIcon(
        "ContentCopy",
        "M16,1H4c-1.1,0 -2,0.9 -2,2v14h2V3h12V1zM19,5H8c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h11c1.1,0 2,-0.9 2,-2V7c0,-1.1 -0.9,-2 -2,-2zM19,21H8V7h11v14z"
    )
}

val Icons.Outlined.ContentPaste: ImageVector by lazy {
    buildOutlinedIcon(
        "ContentPaste",
        "M19,2h-4.18C14.4,0.84 13.3,0 12,0S9.6,0.84 9.18,2H5c-1.1,0 -2,0.9 -2,2v16c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM12,2c0.55,0 1,0.45 1,1s-0.45,1 -1,1 -1,-0.45 -1,-1 0.45,-1 1,-1zM19,20H5V4h2v3h10V4h2v16z"
    )
}

val Icons.Outlined.DarkMode: ImageVector by lazy {
    buildOutlinedIcon(
        "DarkMode",
        "M9.37,5.51C9.19,6.15 9.1,6.82 9.1,7.5c0,4.08 3.32,7.4 7.4,7.4 0.68,0 1.35,-0.09 1.99,-0.27C17.45,17.19 14.93,19 12,19c-3.86,0 -7,-3.14 -7,-7 0,-2.93 1.81,-5.45 4.37,-6.49zM12,3c-4.97,0 -9,4.03 -9,9s4.03,9 9,9 9,-4.03 9,-9c0,-0.46 -0.04,-0.92 -0.1,-1.36 -0.98,1.37 -2.58,2.26 -4.4,2.26 -2.98,0 -5.4,-2.42 -5.4,-5.4 0,-1.81 0.89,-3.42 2.26,-4.4C12.92,3.04 12.46,3 12,3z"
    )
}

val Icons.Outlined.DataSaverOn: ImageVector by lazy {
    buildOutlinedIcon(
        "DataSaverOn",
        "M11,8v3H8v2h3v3h2v-3h3v-2h-3V8H11zM13,2.05v3.03c3.39,0.49 6,3.39 6,6.92 0,0.9 -0.18,1.75 -0.48,2.54l2.6,1.53C21.68,14.83 22,13.45 22,12 22,6.82 18.05,2.55 13,2.05zM12,19c-3.87,0 -7,-3.13 -7,-7 0,-3.53 2.61,-6.43 6,-6.92V2.05C5.94,2.55 2,6.81 2,12c0,5.52 4.47,10 9.99,10 3.31,0 6.24,-1.61 8.06,-4.09l-2.6,-1.53C16.17,17.98 14.21,19 12,19z"
    )
}

val Icons.Outlined.DeleteForever: ImageVector by lazy {
    buildOutlinedIcon(
        "DeleteForever",
        "M14.12,10.47L12,12.59l-2.13,-2.12 -1.41,1.41L10.59,14l-2.12,2.12 1.41,1.41L12,15.41l2.12,2.12 1.41,-1.41L13.41,14l2.12,-2.12 -1.41,-1.41zM15.5,4l-1,-1h-5l-1,1H5v2h14V4h-3.5zM6,19c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7H6v12zM8,9h8v10H8V9z"
    )
}

val Icons.Outlined.Description: ImageVector by lazy {
    buildOutlinedIcon(
        "Description",
        "M8,16h8v2H8zM8,12h8v2H8zM14,2H6c-1.1,0 -2,0.9 -2,2v16c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8l-6,-6zM18,20H6V4h7v5h5v11z"
    )
}

val Icons.Outlined.ExpandLess: ImageVector by lazy {
    buildOutlinedIcon(
        "ExpandLess",
        "M12,8l-6,6 1.41,1.41L12,10.83l4.59,4.58L18,14l-6,-6z"
    )
}

val Icons.Outlined.ExpandMore: ImageVector by lazy {
    buildOutlinedIcon(
        "ExpandMore",
        "M16.59,8.59L12,13.17 7.41,8.59 6,10l6,6 6,-6 -1.41,-1.41z"
    )
}

val Icons.Outlined.Folder: ImageVector by lazy {
    buildOutlinedIcon(
        "Folder",
        "M9.17,6l2,2H20v10H4V6h5.17M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z"
    )
}

val Icons.Outlined.FolderOpen: ImageVector by lazy {
    buildOutlinedIcon(
        "FolderOpen",
        "M20,6h-8l-2,-2H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2zM20,18H4V8h16v10z"
    )
}

val Icons.Outlined.Gavel: ImageVector by lazy {
    buildOutlinedIcon(
        "Gavel",
        "M1,21h12v2H1v-2zM5.24,8.07l2.83,-2.83 14.14,14.14 -2.83,2.83L5.24,8.07zM12.32,1l5.66,5.66 -2.83,2.83 -5.66,-5.66L12.32,1zM3.83,9.48l5.66,5.66 -2.83,2.83L1,12.31l2.83,-2.83z"
    )
}

val Icons.Outlined.History: ImageVector by lazy {
    buildOutlinedIcon(
        "History",
        "M13,3c-4.97,0 -9,4.03 -9,9H1l3.89,3.89 0.07,0.14L9,12H6c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 -3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9zM12,8v5l4.25,2.52 0.77,-1.28 -3.52,-2.09V8H12z"
    )
}

val Icons.Outlined.IosShare: ImageVector by lazy {
    buildOutlinedIcon(
        "IosShare",
        "M16,5l-1.42,1.42 -1.59,-1.59V16h-1.98V4.83L9.42,6.42 8,5l4,-4 4,4zM20,10v11c0,1.1 -0.9,2 -2,2H6c-1.11,0 -2,-0.9 -2,-2V10c0,-1.11 0.89,-2 2,-2h3v2H6v11h12V10h-3V8h3c1.1,0 2,0.89 2,2z"
    )
}

val Icons.Outlined.Language: ImageVector by lazy {
    buildOutlinedIcon(
        "Language",
        "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM18.92,8h-2.95c-0.32,-1.25 -0.78,-2.45 -1.38,-3.56 1.84,0.63 3.37,1.91 4.33,3.56zM12,4.04c0.83,1.2 1.48,2.53 1.91,3.96h-3.82c0.43,-1.43 1.08,-2.76 1.91,-3.96zM4.26,14C4.1,13.36 4,12.69 4,12s0.1,-1.36 0.26,-2h3.38c-0.08,0.66 -0.14,1.32 -0.14,2s0.06,1.34 0.14,2H4.26zM5.08,16h2.95c0.32,1.25 0.78,2.45 1.38,3.56 -1.84,-0.63 -3.37,-1.9 -4.33,-3.56zM8.03,8H5.08c0.96,-1.66 2.49,-2.93 4.33,-3.56C8.81,5.55 8.35,6.75 8.03,8zM12,19.96c-0.83,-1.2 -1.48,-2.53 -1.91,-3.96h3.82c-0.43,1.43 -1.08,2.76 -1.91,3.96zM14.34,14H9.66c-0.09,-0.66 -0.16,-1.32 -0.16,-2s0.07,-1.35 0.16,-2h4.68c0.09,0.65 0.16,1.32 0.16,2s-0.07,1.34 -0.16,2zM14.59,19.56c0.6,-1.11 1.06,-2.31 1.38,-3.56h2.95c-0.96,1.65 -2.49,2.93 -4.33,3.56zM16.36,14c0.08,-0.66 0.14,-1.32 0.14,-2s-0.06,-1.34 -0.14,-2h3.38c0.16,0.64 0.26,1.31 0.26,2s-0.1,1.36 -0.26,2h-3.38z"
    )
}

val Icons.Outlined.Link: ImageVector by lazy {
    buildOutlinedIcon(
        "Link",
        "M17,7h-4v2h4c1.65,0 3,1.35 3,3s-1.35,3 -3,3h-4v2h4c2.76,0 5,-2.24 5,-5s-2.24,-5 -5,-5zM11,15H7c-1.65,0 -3,-1.35 -3,-3s1.35,-3 3,-3h4V7H7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5h4v-2zM8,11h8v2H8z"
    )
}

val Icons.Outlined.Memory: ImageVector by lazy {
    buildOutlinedIcon(
        "Memory",
        "M15,9H9v6h6V9zM13,13h-2v-2h2v2zM21,11V9h-2V7c0,-1.1 -0.9,-2 -2,-2h-2V3h-2v2h-2V3H9v2H7c-1.1,0 -2,0.9 -2,2v2H3v2h2v2H3v2h2v2c0,1.1 0.9,2 2,2h2v2h2v-2h2v2h2v-2h2c1.1,0 2,-0.9 2,-2v-2h2v-2h-2v-2h2zM17,17H7V7h10v10z"
    )
}

val Icons.Outlined.Palette: ImageVector by lazy {
    buildOutlinedIcon(
        "Palette",
        "M12,22C6.49,22 2,17.51 2,12S6.49,2 12,2s10,4.04 10,9c0,3.31 -2.69,6 -6,6h-1.77c-0.28,0 -0.5,0.22 -0.5,0.5 0,0.12 0.05,0.23 0.13,0.33 0.41,0.47 0.64,1.06 0.64,1.67 0,1.38 -1.12,2.5 -2.5,2.5zM12,4c-4.41,0 -8,3.59 -8,8s3.59,8 8,8c0.28,0 0.5,-0.22 0.5,-0.5 0,-0.16 -0.08,-0.28 -0.14,-0.35 -0.41,-0.46 -0.63,-1.05 -0.63,-1.65 0,-1.38 1.12,-2.5 2.5,-2.5H16c2.21,0 4,-1.79 4,-4 0,-3.86 -3.59,-7 -8,-7zM6.5,11.5m-1.5,0a1.5,1.5 0,1 1,3 0a1.5,1.5 0,1 1,-3 0M9.5,7.5m-1.5,0a1.5,1.5 0,1 1,3 0a1.5,1.5 0,1 1,-3 0M14.5,7.5m-1.5,0a1.5,1.5 0,1 1,3 0a1.5,1.5 0,1 1,-3 0M17.5,11.5m-1.5,0a1.5,1.5 0,1 1,3 0a1.5,1.5 0,1 1,-3 0"
    )
}

val Icons.Outlined.Payments: ImageVector by lazy {
    buildOutlinedIcon(
        "Payments",
        "M19,14V6c0,-1.1 -0.9,-2 -2,-2H3c-1.1,0 -2,0.9 -2,2v8c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2zM17,14H3V6h14v8zM10,7c-1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3 -1.34,-3 -3,-3zM23,7v11c0,1.1 -0.9,2 -2,2H4v-2h17V7h2z"
    )
}

val Icons.Outlined.PersonAdd: ImageVector by lazy {
    buildOutlinedIcon(
        "PersonAdd",
        "M15,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM15,6c1.1,0 2,0.9 2,2s-0.9,2 -2,2 -2,-0.9 -2,-2 0.9,-2 2,-2zM15,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4zM9,18c0.22,-0.72 3.31,-2 6,-2 2.7,0 5.8,1.29 6,2H9zM6,15v-3h3v-2H6V7H4v3H1v2h3v3z"
    )
}

val Icons.Outlined.PhoneAndroid: ImageVector by lazy {
    buildOutlinedIcon(
        "PhoneAndroid",
        "M16,1H8C6.34,1 5,2.34 5,4v16c0,1.66 1.34,3 3,3h8c1.66,0 3,-1.34 3,-3V4c0,-1.66 -1.34,-3 -3,-3zM17,18H7V4h10v14zM14,21h-4v-1h4v1z"
    )
}

val Icons.Outlined.PrivacyTip: ImageVector by lazy {
    buildOutlinedIcon(
        "PrivacyTip",
        "M12,3.19l7,3.11V11c0,4.52 -2.98,8.69 -7,9.93 -4.02,-1.24 -7,-5.41 -7,-9.93V6.3l7,-3.11M12,1L3,5v6c0,5.55 3.84,10.74 9,12 5.16,-1.26 9,-6.45 9,-12V5l-9,-4zM11,7h2v2h-2V7zM11,11h2v6h-2v-6z"
    )
}

val Icons.Outlined.ReportProblem: ImageVector by lazy {
    buildOutlinedIcon(
        "ReportProblem",
        "M12,5.99L19.53,19H4.47L12,5.99M12,2L1,21h22L12,2zM13,16h-2v2h2v-2zM13,10h-2v4h2v-4z"
    )
}

val Icons.Outlined.Save: ImageVector by lazy {
    buildOutlinedIcon(
        "Save",
        "M17,3H5c-1.11,0 -2,0.9 -2,2v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V7l-4,-4zM19,19H5V5h11.17L19,7.83V19zM12,12c-1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3 -1.34,-3 -3,-3zM6,6h9v4H6z"
    )
}

val Icons.Outlined.Schedule: ImageVector by lazy {
    buildOutlinedIcon(
        "Schedule",
        "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8zM12.5,7H11v6l5.25,3.15 0.75,-1.23 -4.5,-2.67z"
    )
}

val Icons.Outlined.Shield: ImageVector by lazy {
    buildOutlinedIcon(
        "Shield",
        "M12,2L4,5v6.09c0,5.05 3.41,9.76 8,10.91 4.59,-1.15 8,-5.86 8,-10.91V5l-8,-3zM18,11.09c0,4 -2.55,7.7 -6,8.83 -3.45,-1.13 -6,-4.82 -6,-8.83v-4.7l6,-2.25 6,2.25v4.7z"
    )
}

val Icons.Outlined.StarBorder: ImageVector by lazy {
    buildOutlinedIcon(
        "StarBorder",
        "M22,9.24l-7.19,-0.62L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21 12,17.27 18.18,21l-1.63,-7.03L22,9.24zM12,15.4l-3.76,2.27 1,-4.28 -3.32,-2.88 4.38,-0.38L12,6.1l1.71,4.04 4.38,0.38 -3.32,2.88 1,4.28L12,15.4z"
    )
}

val Icons.Outlined.Storage: ImageVector by lazy {
    buildOutlinedIcon(
        "Storage",
        "M2,20h20v-4H2v4zM4,17h2v2H4v-2zM2,4v4h20V4H2zM6,7H4V5h2v2zM2,14h20v-4H2v4zM4,11h2v2H4v-2z"
    )
}

val Icons.Outlined.SupportAgent: ImageVector by lazy {
    buildOutlinedIcon(
        "SupportAgent",
        "M21,12.22C21,6.73 16.74,3 12,3c-4.69,0 -9,3.65 -9,9.28C2.4,12.62 2,13.26 2,14v2c0,1.1 0.9,2 2,2h1v-6.1c0,-3.87 3.13,-7 7,-7s7,3.13 7,7V19h-8v2h8c1.1,0 2,-0.9 2,-2v-1.22c0.59,-0.31 1,-0.92 1,-1.64v-2.3C22,13.14 21.59,12.53 21,12.22zM9,13m-1,0a1,1 0,1 1,2 0a1,1 0,1 1,-2 0M15,13m-1,0a1,1 0,1 1,2 0a1,1 0,1 1,-2 0M18,11.03C17.52,8.18 15.04,6 12.05,6c-3.03,0 -6.29,2.51 -6.03,6.45 2.47,-1.01 4.33,-3.21 4.86,-5.89 1.31,2.63 4,4.44 7.12,4.47z"
    )
}

val Icons.Outlined.Tag: ImageVector by lazy {
    buildOutlinedIcon(
        "Tag",
        "M20,10V8h-4V4h-2v4h-4V4H8v4H4v2h4v4H4v2h4v4h2v-4h4v4h2v-4h4v-2h-4v-4H20zM14,14h-4v-4h4V14z"
    )
}

val Icons.Outlined.TextFields: ImageVector by lazy {
    buildOutlinedIcon(
        "TextFields",
        "M2.5,4v3h5v12h3V7h5V4H2.5zM21.5,9h-9v3h3v7h3v-7h3V9z"
    )
}

val Icons.Outlined.Title: ImageVector by lazy {
    buildOutlinedIcon(
        "Title",
        "M5,4v3h5.5v12h3V7H19V4H5z"
    )
}

val Icons.Outlined.Translate: ImageVector by lazy {
    buildOutlinedIcon(
        "Translate",
        "M12.87,15.07l-2.54,-2.51 0.03,-0.03c1.74,-1.94 2.98,-4.17 3.71,-6.53H17V4h-7V2H8v2H1v1.99h11.17C11.5,7.92 10.44,9.75 9,11.35 8.07,10.32 7.3,9.19 6.69,8h-2c0.73,1.63 1.73,3.17 2.98,4.56l-5.09,5.02L4,19l5,-5 3.11,3.11 0.76,-2.04zM18.5,10h-2L12,22h2l1.12,-3h4.75L21,22h2l-4.5,-12zM15.88,17l1.62,-4.33L19.12,17h-3.24z"
    )
}

val Icons.Outlined.Tune: ImageVector by lazy {
    buildOutlinedIcon(
        "Tune",
        "M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2h10zM15,9h2V7h4V5h-4V3h-2v6z"
    )
}

val Icons.Outlined.Verified: ImageVector by lazy {
    buildOutlinedIcon(
        "Verified",
        "M23,12l-2.44,-2.79 0.34,-3.69 -3.61,-0.82 -1.89,-3.2L12,2.96 8.6,1.5 6.71,4.69 3.1,5.5 3.44,9.2 1,12l2.44,2.79 -0.34,3.7 3.61,0.82L8.6,22.5l3.4,-1.47 3.4,1.46 1.89,-3.19 3.61,-0.82 -0.34,-3.69L23,12zM19.05,13.47l-0.56,0.65 0.08,0.85 0.18,1.95 -1.9,0.43 -0.84,0.19 -0.44,0.74 -0.99,1.68 -1.78,-0.77 -0.8,-0.34 -0.79,0.34 -1.78,0.77 -0.99,-1.67 -0.44,-0.74 -0.84,-0.19 -1.9,-0.43 0.18,-1.96 0.08,-0.85 -0.56,-0.65 -1.29,-1.47 1.29,-1.48 0.56,-0.65 -0.08,-0.85 -0.18,-1.95 1.9,-0.43 0.84,-0.19 0.44,-0.74 0.99,-1.68 1.78,0.77 0.8,0.34 0.79,-0.34 1.78,-0.77 0.99,1.68 0.44,0.74 0.84,0.19 1.9,0.43 -0.18,1.95 -0.08,0.85 0.56,0.65 1.29,1.47 -1.29,1.48zM10.09,13.75l-2.32,-2.33 -1.48,1.49 3.8,3.81 7.34,-7.36 -1.48,-1.49z"
    )
}

val Icons.Outlined.VerifiedUser: ImageVector by lazy {
    buildOutlinedIcon(
        "VerifiedUser",
        "M12,1L3,5v6c0,5.55 3.84,10.74 9,12 5.16,-1.26 9,-6.45 9,-12V5l-9,-4zM19,11c0,4.52 -2.98,8.69 -7,9.93 -4.02,-1.24 -7,-5.41 -7,-9.93V6.3l7,-3.11 7,3.11V11zM7.41,11.59L6,13l4,4 8,-8 -1.41,-1.42L10,14.17z"
    )
}

val Icons.Outlined.VideoFile: ImageVector by lazy {
    buildOutlinedIcon(
        "VideoFile",
        "M14,2H6c-1.1,0 -2,0.9 -2,2v16c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V8l-6,-6zM6,20V4h7v5h5v11H6zM14,14l2,-1.06v4.12L14,16v1c0,0.55 -0.45,1 -1,1H9c-0.55,0 -1,-0.45 -1,-1v-4c0,-0.55 0.45,-1 1,-1h4c0.55,0 1,0.45 1,1V14z"
    )
}

val Icons.Outlined.VideoLibrary: ImageVector by lazy {
    buildOutlinedIcon(
        "VideoLibrary",
        "M4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6zM20,2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM20,16H8V4h12v12zM12,5.5v9l6,-4.5z"
    )
}

val Icons.Outlined.WorkspacePremium: ImageVector by lazy {
    buildOutlinedIcon(
        "WorkspacePremium",
        "M9.68,13.69L12,11.93l2.31,1.76 -0.88,-2.85L15.75,9h-2.84L12,6.19 11.09,9H8.25l2.31,1.84 -0.88,2.85zM20,10c0,-4.42 -3.58,-8 -8,-8s-8,3.58 -8,8c0,2.03 0.76,3.87 2,5.28V23l6,-2 6,2v-7.72c1.24,-1.41 2,-3.25 2,-5.28zM12,4c3.31,0 6,2.69 6,6s-2.69,6 -6,6 -6,-2.69 -6,-6 2.69,-6 6,-6zM12,19l-4,1.02v-3.1c1.18,0.68 2.54,1.08 4,1.08s2.82,-0.4 4,-1.08v3.1L12,19z"
    )
}

val Icons.Outlined.Brush: ImageVector by lazy {
    buildOutlinedIcon(
        "Brush",
        "M7,14c-1.66,0 -3,1.34 -3,3 0,1.31 -1.16,2 -2,2 0.92,1.22 2.49,2 4,2 2.21,0 4,-1.79 4,-4 0,-1.66 -1.34,-3 -3,-3zM20.71,4.63l-1.34,-1.34c-0.39,-0.39 -1.02,-0.39 -1.41,0L9,12.25 11.75,15l8.96,-8.96c0.39,-0.39 0.39,-1.02 0,-1.41z"
    )
}

val Icons.Outlined.ContentCut: ImageVector by lazy {
    buildOutlinedIcon(
        "ContentCut",
        "M9.64,7.64c0.23,-0.5 0.36,-1.05 0.36,-1.64 0,-2.21 -1.79,-4 -4,-4S2,3.79 2,6s1.79,4 4,4c0.59,0 1.14,-0.13 1.64,-0.36L10,12l-2.36,2.36C7.14,14.13 6.59,14 6,14c-2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4c0,-0.59 -0.13,-1.14 -0.36,-1.64L12,14l7,7h3v-1L9.64,7.64zM6,8c-1.1,0 -2,-0.89 -2,-2s0.9,-2 2,-2 2,0.89 2,2 -0.9,2 -2,2zM6,20c-1.1,0 -2,-0.89 -2,-2s0.9,-2 2,-2 2,0.89 2,2 -0.9,2 -2,2zM12,12.5c-0.28,0 -0.5,-0.22 -0.5,-0.5s0.22,-0.5 0.5,-0.5 0.5,0.22 0.5,0.5 -0.22,0.5 -0.5,0.5zM19,3l-6,6 2,2 7,-7V3h-3z"
    )
}

val Icons.Outlined.Dashboard: ImageVector by lazy {
    buildOutlinedIcon(
        "Dashboard",
        "M19,5v2h-4V5h4M9,5v6H5V5h4m10,8v6h-4v-6h4M9,17v2H5v-2h4M21,3h-8v6h8V3zM11,3H3v10h8V3zM21,11h-8v10h8V11zM11,15H3v6h8v-6z"
    )
}

val Icons.Outlined.EditNote: ImageVector by lazy {
    buildOutlinedIcon(
        "EditNote",
        "M3,10h11v2H3V10zM3,8h11V6H3V8zM3,16h7v-2H3V16zM18.01,12.87l0.71,-0.71c0.39,-0.39 1.02,-0.39 1.41,0l0.71,0.71c0.39,0.39 0.39,1.02 0,1.41l-0.71,0.71L18.01,12.87zM17.3,13.58l-5.3,5.3V21h2.12l5.3,-5.3L17.3,13.58z"
    )
}

val Icons.Outlined.FiberManualRecord: ImageVector by lazy {
    buildOutlinedIcon(
        "FiberManualRecord",
        "M12,6c3.31,0 6,2.69 6,6s-2.69,6 -6,6 -6,-2.69 -6,-6 2.69,-6 6,-6m0,-2c-4.42,0 -8,3.58 -8,8s3.58,8 8,8 8,-3.58 8,-8 -3.58,-8 -8,-8z"
    )
}

val Icons.Outlined.GraphicEq: ImageVector by lazy {
    buildOutlinedIcon(
        "GraphicEq",
        "M7,18h2V6H7v12zM11,22h2V2h-2v20zM3,14h2v-4H3v4zM15,18h2V6h-2v12zM19,10v4h2v-4h-2z"
    )
}

val Icons.Outlined.Mic: ImageVector by lazy {
    buildOutlinedIcon(
        "Mic",
        "M12,14c1.66,0 3,-1.34 3,-3V5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c3.28,-0.49 6,-3.31 6,-6.72h-1.7z"
    )
}

val Icons.Outlined.Pause: ImageVector by lazy {
    buildOutlinedIcon(
        "Pause",
        "M6,19h4V5H6v14zM14,5v14h4V5h-4z"
    )
}

val Icons.Outlined.Poll: ImageVector by lazy {
    buildOutlinedIcon(
        "Poll",
        "M19,3H5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2zM19,19H5V5h14v14zM7,10h2v7H7zM11,7h2v10h-2zM15,13h2v4h-2z"
    )
}

val Icons.Outlined.RemoveRedEye: ImageVector by lazy {
    buildOutlinedIcon(
        "RemoveRedEye",
        "M12,6c3.79,0 7.17,2.13 8.82,5.5C19.17,14.87 15.79,17 12,17s-7.17,-2.13 -8.82,-5.5C4.83,8.13 8.21,6 12,6m0,-2C7,4 2.73,7.11 1,11.5 2.73,15.89 7,19 12,19s9.27,-3.11 11,-7.5C21.27,7.11 17,4 12,4zM12,9c1.38,0 2.5,1.12 2.5,2.5S13.38,14 12,14s-2.5,-1.12 -2.5,-2.5S10.62,9 12,9m0,-2c-2.48,0 -4.5,2.02 -4.5,4.5S9.52,16 12,16s4.5,-2.02 4.5,-4.5S14.48,7 12,7z"
    )
}

val Icons.Outlined.Restore: ImageVector by lazy {
    buildOutlinedIcon(
        "Restore",
        "M13,3c-4.97,0 -9,4.03 -9,9H1l3.89,3.89 0.07,0.14L9,12H6c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 -3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9zM12,8v5l4.25,2.52 0.77,-1.28 -3.52,-2.09V8H12z"
    )
}

val Icons.Outlined.Security: ImageVector by lazy {
    buildOutlinedIcon(
        "Security",
        "M12,1L3,5v6c0,5.55 3.84,10.74 9,12 5.16,-1.26 9,-6.45 9,-12V5l-9,-4zM12,11.99h7c-0.53,4.12 -3.28,7.79 -7,8.94V12H5V6.3l7,-3.11v8.8z"
    )
}

val Icons.Outlined.Stop: ImageVector by lazy {
    buildOutlinedIcon(
        "Stop",
        "M16,8v8H8V8h8m2,-2H6v12h12V6z"
    )
}

val Icons.Outlined.Subtitles: ImageVector by lazy {
    buildOutlinedIcon(
        "Subtitles",
        "M20,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2zM20,18H4V6h16v12zM6,10h2v2H6zM6,14h8v2H6zM16,14h2v2h-2zM10,10h8v2h-8z"
    )
}

val Icons.Outlined.Timeline: ImageVector by lazy {
    buildOutlinedIcon(
        "Timeline",
        "M23,8c0,1.1 -0.9,2 -2,2 -0.18,0 -0.35,-0.02 -0.51,-0.07l-3.56,3.55c0.05,0.16 0.07,0.34 0.07,0.52 0,1.1 -0.9,2 -2,2s-2,-0.9 -2,-2c0,-0.18 0.02,-0.36 0.07,-0.52l-2.55,-2.55c-0.16,0.05 -0.34,0.07 -0.52,0.07s-0.36,-0.02 -0.52,-0.07l-4.55,4.56C4.98,15.65 5,15.82 5,16c0,1.1 -0.9,2 -2,2s-2,-0.9 -2,-2 0.9,-2 2,-2c0.18,0 0.35,0.02 0.51,0.07l4.56,-4.55C8.02,9.36 8,9.18 8,9c0,-1.1 0.9,-2 2,-2s2,0.9 2,2c0,0.18 -0.02,0.36 -0.07,0.52l2.55,2.55c0.16,-0.05 0.34,-0.07 0.52,-0.07s0.36,0.02 0.52,0.07l3.55,-3.56C19.02,8.35 19,8.18 19,8c0,-1.1 0.9,-2 2,-2s2,0.9 2,2z"
    )
}

val Icons.Outlined.TouchApp: ImageVector by lazy {
    buildOutlinedIcon(
        "TouchApp",
        "M9,11.24V7.5C9,6.12 10.12,5 11.5,5S14,6.12 14,7.5v3.74c1.21,-0.81 2,-2.18 2,-3.74C16,5.01 13.99,3 11.5,3S7,5.01 7,7.5c0,1.56 0.79,2.93 2,3.74zM18.84,15.87l-4.54,-2.26c-0.17,-0.07 -0.35,-0.11 -0.54,-0.11H13v-6c0,-0.83 -0.67,-1.5 -1.5,-1.5S10,6.67 10,7.5v10.74l-3.43,-0.72c-0.08,-0.01 -0.15,-0.03 -0.24,-0.03 -0.31,0 -0.59,0.13 -0.79,0.33l-0.79,0.8 4.94,4.94c0.27,0.27 0.65,0.44 1.06,0.44h6.79c0.75,0 1.33,-0.55 1.44,-1.28l0.75,-5.27c0.01,-0.07 0.02,-0.14 0.02,-0.2 0,-0.62 -0.38,-1.16 -0.91,-1.38z"
    )
}

val Icons.Outlined.Undo: ImageVector by lazy {
    buildOutlinedIcon(
        "Undo",
        "M12.5,8c-2.65,0 -5.05,0.99 -6.9,2.6L2,7v9h9l-3.62,-3.62c1.39,-1.16 3.16,-1.88 5.12,-1.88 3.54,0 6.55,2.31 7.6,5.5l2.37,-0.78C21.08,11.03 17.15,8 12.5,8z"
    )
}

val Icons.Outlined.Videocam: ImageVector by lazy {
    buildOutlinedIcon(
        "Videocam",
        "M15,8v8H5V8h10m1,-2H4c-0.55,0 -1,0.45 -1,1v10c0,0.55 0.45,1 1,1h12c0.55,0 1,-0.45 1,-1v-3.5l4,4v-11l-4,4V7c0,-0.55 -0.45,-1 -1,-1z"
    )
}

val Icons.Outlined.VolumeUp: ImageVector by lazy {
    buildOutlinedIcon(
        "VolumeUp",
        "M3,9v6h4l5,5V4L7,9H3zM10,8.83v6.34L7.83,13H5v-2h2.83L10,8.83zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z"
    )
}

val Icons.Outlined.VolumeOff: ImageVector by lazy {
    buildOutlinedIcon(
        "VolumeOff",
        "M4.34,2.93L2.93,4.34 7.29,8.7 7,9H3v6h4l5,5v-6.59l4.18,4.18c-0.65,0.49 -1.38,0.88 -2.18,1.11v2.06c1.34,-0.3 2.57,-0.92 3.61,-1.75l2.05,2.05 1.41,-1.41L4.34,2.93zM10,15.17L7.83,13H5v-2h2.83l0.88,-0.88L10,11.41v3.76zM19,12c0,0.82 -0.15,1.61 -0.41,2.34l1.53,1.53c0.56,-1.17 0.88,-2.48 0.88,-3.87 0,-4.28 -2.99,-7.86 -7,-8.77v2.06c2.89,0.86 5,3.54 5,6.71zM12,4l-1.88,1.88L12,7.76zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v1.79l2.48,2.48c0.01,-0.08 0.02,-0.16 0.02,-0.24z"
    )
}

val Icons.Outlined.PushPin: ImageVector by lazy {
    buildOutlinedIcon(
        "PushPin",
        "M14,4v5c0,1.12 0.37,2.16 1,3H9c0.65,-0.86 1,-1.9 1,-3V4H14M17,2H7C6.45,2 6,2.45 6,3c0,0.55 0.45,1 1,1h1v5c0,1.66 -1.34,3 -3,3v2h5.97v7l1,1l1,-1v-7H19v-2c-1.66,0 -3,-1.34 -3,-3V4h1c0.55,0 1,-0.45 1,-1C18,2.45 17.55,2 17,2L17,2z"
    )
}

val Icons.Outlined.NoteAdd: ImageVector by lazy {
    buildOutlinedIcon(
        "NoteAdd",
        "M13,11h-2v3H8v2h3v3h2v-3h3v-2h-3V11zM14,2H6C4.9,2 4,2.9 4,4v16c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8L14,2zM18,20H6V4h7v5h5V20z"
    )
}

val Icons.Outlined.Archive: ImageVector by lazy {
    buildOutlinedIcon(
        "Archive",
        "M20.54,5.23l-1.39,-1.68C18.88,3.21 18.47,3 18,3H6c-0.47,0 -0.88,0.21 -1.16,0.55L3.46,5.23C3.17,5.57 3,6.02 3,6.5V19c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V6.5c0,-0.48 -0.17,-0.93 -0.46,-1.27zM6.24,5h11.52l0.83,1H5.42L6.24,5zM5,19V8h14v11H5zM11,10v3.59l-1.79,-1.79 -1.42,1.41L12,17.41l4.21,-4.2 -1.42,-1.41L13,13.59V10H11z"
    )
}

val Icons.Outlined.Unarchive: ImageVector by lazy {
    buildOutlinedIcon(
        "Unarchive",
        "M20.54,5.23l-1.39,-1.68C18.88,3.21 18.47,3 18,3H6c-0.47,0 -0.88,0.21 -1.16,0.55L3.46,5.23C3.17,5.57 3,6.02 3,6.5V19c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V6.5c0,-0.48 -0.17,-0.93 -0.46,-1.27zM6.24,5h11.52l0.81,0.97H5.44L6.24,5zM5,19V8h14v11H5zM8.45,14h2.05v3h3v-3h2.05L12,10.45L8.45,14z"
    )
}

val Icons.Outlined.PlayArrow: ImageVector by lazy {
    buildOutlinedIcon(
        "PlayArrow",
        "M10,8.64L15.27,12 10,15.36V8.64M8,5v14l11,-7L8,5z"
    )
}

val Icons.Outlined.FastRewind: ImageVector by lazy {
    buildOutlinedIcon(
        "FastRewind",
        "M18,9.86v4.28L14.97,12 18,9.86M9,9.86v4.28L5.97,12 9,9.86M20,6l-8.5,6 8.5,6V6zM11,6l-8.5,6 8.5,6V6z"
    )
}

val Icons.Outlined.FastForward: ImageVector by lazy {
    buildOutlinedIcon(
        "FastForward",
        "M15,9.86L18.03,12 15,14.14V9.86M6,9.86L9.03,12 6,14.14V9.86M13,6v12l8.5,-6L13,6zM4,6v12l8.5,-6L4,6z"
    )
}

val Icons.Outlined.RestartAlt: ImageVector by lazy {
    buildOutlinedIcon(
        "RestartAlt",
        "M12,5V2L8,6l4,4V7c3.31,0 6,2.69 6,6 0,2.97 -2.17,5.43 -5,5.91v2.02c3.95,-0.49 7,-3.85 7,-7.93 0,-4.42 -3.58,-8 -8,-8zM6,13c0,-1.65 0.67,-3.15 1.76,-4.24L6.34,7.34C4.9,8.79 4,10.79 4,13c0,4.08 3.05,7.44 7,7.93v-2.02c-2.83,-0.48 -5,-2.94 -5,-5.91z"
    )
}

val Icons.Outlined.FormatListBulleted: ImageVector by lazy {
    buildOutlinedIcon(
        "FormatListBulleted",
        "M4,10.5c-0.83,0 -1.5,0.67 -1.5,1.5s0.67,1.5 1.5,1.5 1.5,-0.67 1.5,-1.5 -0.67,-1.5 -1.5,-1.5zM4,4.5C3.17,4.5 2.5,5.17 2.5,6S3.17,7.5 4,7.5 5.5,6.83 5.5,6 4.83,4.5 4,4.5zM4,16.5c-0.83,0 -1.5,0.68 -1.5,1.5s0.68,1.5 1.5,1.5 1.5,-0.68 1.5,-1.5 -0.67,-1.5 -1.5,-1.5zM7,19h14v-2H7v2zM7,13h14v-2H7v2zM7,5v2h14V5H7z"
    )
}

val Icons.Outlined.Redo: ImageVector by lazy {
    buildOutlinedIcon(
        "Redo",
        "M18.4,10.6C16.55,8.99 14.15,8 11.5,8c-4.65,0 -8.58,3.03 -9.96,7.22L3.9,16c1.05,-3.19 4.05,-5.5 7.6,-5.5 1.95,0 3.73,0.72 5.12,1.88L13,16h9V7l-3.6,3.6z"
    )
}

val Icons.Outlined.Flip: ImageVector by lazy {
    buildOutlinedIcon(
        "Flip",
        "M15,21h2v-2h-2v2zM19,9h2V7h-2v2zM3,5v14c0,1.1 0.9,2 2,2h4v-2H5V5h4V3H5c-1.1,0 -2,0.9 -2,2zM19,3v2h2c0,-1.1 -0.9,-2 -2,-2zM11,23h2V1h-2v22zM19,17h2v-2h-2v2zM15,5h2V3h-2v2zM19,13h2v-2h-2v2zM19,21c1.1,0 2,-0.9 2,-2h-2v2z"
    )
}

val Icons.Outlined.PictureInPictureAlt: ImageVector by lazy {
    buildOutlinedIcon(
        "PictureInPictureAlt",
        "M19,11h-8v6h8V11zM23,19V4.98C23,3.88 22.1,3 21,3H3C1.9,3 1,3.88 1,4.98V19c0,1.1 0.9,2 2,2h18C22.1,21 23,20.1 23,19zM21,19.02H3V4.97h18V19.02z"
    )
}

val Icons.Outlined.FormatAlignLeft: ImageVector by lazy {
    buildOutlinedIcon(
        "FormatAlignLeft",
        "M15,15H3v2h12V15zM15,7H3v2h12V7zM3,13h18v-2H3V13zM3,21h18v-2H3V21zM3,3v2h18V3H3z"
    )
}

val Icons.Outlined.FormatAlignCenter: ImageVector by lazy {
    buildOutlinedIcon(
        "FormatAlignCenter",
        "M7,15v2h10v-2H7zM3,21h18v-2H3V21zM3,13h18v-2H3V13zM7,7v2h10V7H7zM3,3v2h18V3H3z"
    )
}

val Icons.Outlined.FormatAlignRight: ImageVector by lazy {
    buildOutlinedIcon(
        "FormatAlignRight",
        "M3,21h18v-2H3V21zM9,17h12v-2H9V17zM3,13h18v-2H3V13zM9,9h12V7H9V9zM3,3v2h18V3H3z"
    )
}
