package com.example.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainViewModel
import com.example.NotificationItem
import com.example.ui.theme.KindlyBackground
import com.example.ui.theme.KindlyCoral
import com.example.ui.theme.KindlyInk
import com.example.ui.theme.KindlyMist
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FeedScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {
    var showClearDialog by remember {
        mutableStateOf(false)
    }

    var selectedNotification by remember {
        mutableStateOf<NotificationItem?>(null)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KindlyBackground)
    ) {

        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 15.dp,
                    vertical = 15.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { vm.navigateBack() }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = KindlyInk
                )
            }

            Text(
                text = "NOTIFICATIONS",
                fontFamily = GoogleSans,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = KindlyInk,
                modifier = Modifier.weight(1f)
            )

            TextButton(
                onClick = {
                    showClearDialog = true
                },
                enabled = vm.feedItems.isNotEmpty()
            ) {
                Text(
                    text = "Clear all",
                    color = if (vm.feedItems.isNotEmpty())
                        KindlyCoral else Color.Gray
                )
            }
        }

        // Unread notification count
        Text(
            text = "${vm.unreadNotificationCount} unread notifications",
            fontSize = 13.sp,
            color = Color.Gray,
            modifier = Modifier.padding(
                horizontal = 20.dp,
                vertical = 8.dp
            )
        )

        // Empty notification state
        if (vm.feedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment =
                        Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No notifications",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = KindlyInk
                    )

                    Spacer(
                        modifier = Modifier.height(8.dp)
                    )

                    Text(
                        text = "Your activity will appear here.",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                }
            }
        } else {
            // Display notification list
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(
                    bottom = 20.dp
                ),
                verticalArrangement =
                    Arrangement.spacedBy(15.dp)
            ) {
                items(
                    items = vm.feedItems,
                    key = { it.id }
                ) { notification ->

                    FeedCard(
                        notification = notification,
                        initials = vm.userInitials,
                        onToggleRead = {
                            vm.toggleNotificationRead(
                                notification.id
                            )
                        },
                        onDelete = {
                            selectedNotification =
                                notification
                        }
                    )
                }
            }
        }
    }

    // Delete individual notification confirmation
    selectedNotification?.let { notification ->

        AlertDialog(
            onDismissRequest = {
                selectedNotification = null
            },
            title = {
                Text("Delete notification?")
            },
            text = {
                Text(
                    "Are you sure you want to delete this notification?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteNotification(
                            notification.id
                        )
                        selectedNotification = null
                    }
                ) {
                    Text(
                        "Delete",
                        color = KindlyCoral
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        selectedNotification = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Clear all notifications confirmation
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = {
                showClearDialog = false
            },
            title = {
                Text("Clear all notifications?")
            },
            text = {
                Text(
                    "All notifications will be permanently deleted."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.clearAllNotifications()
                        showClearDialog = false
                    }
                ) {
                    Text(
                        "Clear all",
                        color = KindlyCoral
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun FeedCard(
    notification: NotificationItem,
    initials: String,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit
) {
    val formattedDate = remember(
        notification.timestamp
    ) {
        if (notification.timestamp == 0L) {
            "Date unavailable"
        } else {
            SimpleDateFormat(
                "dd MMM yyyy, hh:mm a",
                Locale.getDefault()
            ).format(
                Date(notification.timestamp)
            )
        }
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor =
                if (notification.isRead) {
                    Color.White
                } else {
                    KindlyCoral.copy(alpha = 0.06f)
                }
        ),
        border = BorderStroke(
            1.dp,
            if (notification.isRead)
                KindlyMist else KindlyCoral
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // User initials
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            KindlyCoral.copy(
                                alpha = 0.15f
                            ),
                            CircleShape
                        )
                        .border(
                            1.dp,
                            KindlyCoral,
                            CircleShape
                        )
                ) {
                    Text(
                        text = initials,
                        fontFamily = GoogleSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = KindlyCoral
                    )
                }

                Spacer(
                    modifier = Modifier.width(15.dp)
                )

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    // Notification message
                    Text(
                        text = notification.message,
                        fontFamily = GoogleSans,
                        fontWeight =
                            if (notification.isRead)
                                FontWeight.Normal
                            else FontWeight.Bold,
                        fontSize = 14.sp,
                        color = KindlyInk
                    )

                    Spacer(
                        modifier = Modifier.height(6.dp)
                    )

                    // Timestamp
                    Text(
                        text = formattedDate,
                        fontSize = 12.sp,
                        color = Color.Gray
                    )

                    Spacer(
                        modifier = Modifier.height(4.dp)
                    )

                    // Read status
                    Text(
                        text =
                            if (notification.isRead)
                                "Read" else "Unread",
                        fontSize = 12.sp,
                        color =
                            if (notification.isRead)
                                Color.Gray
                            else KindlyCoral
                    )
                }
            }

            Spacer(
                modifier = Modifier.height(10.dp)
            )

            HorizontalDivider(
                color = KindlyMist
            )

            // Notification actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.End,
                verticalAlignment =
                    Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onToggleRead
                ) {
                    Text(
                        text =
                            if (notification.isRead)
                                "Mark as unread"
                            else "Mark as read",
                        color = KindlyInk,
                        fontSize = 12.sp
                    )
                }

                TextButton(
                    onClick = onDelete
                ) {
                    Text(
                        text = "Delete",
                        color = KindlyCoral,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
