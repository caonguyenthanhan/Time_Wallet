package com.timewallet.mvp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timewallet.mvp.ui.i18n.tr
import com.timewallet.mvp.ui.theme.WalletCardBg
import com.timewallet.mvp.ui.theme.WalletDangerBg
import com.timewallet.mvp.ui.theme.WalletDangerSolid
import com.timewallet.mvp.ui.theme.WalletDangerText
import com.timewallet.mvp.ui.theme.WalletInk
import com.timewallet.mvp.ui.theme.WalletMuted
import com.timewallet.mvp.ui.theme.WalletSoftNeutral

/**
 * v1.0.11: quản lý dữ liệu (xuất JSON, nạp dữ liệu mẫu, xóa toàn bộ) chuyển từ màn Nhật ký sang menu phụ.
 * Hành vi giữ nguyên: xóa toàn bộ vẫn cần xác nhận riêng; không có thay đổi nào ở tầng dữ liệu.
 */
@Composable
fun DataManagementDialog(
    onDismiss: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit = {},
    onLoadSampleData: () -> Unit,
    onClearAllData: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = WalletCardBg,
            title = { Text(tr("Xóa toàn bộ bản ghi?", "Delete all records?"), fontWeight = FontWeight.ExtraBold, color = WalletInk) },
            text = {
                Text(
                    tr(
                        "Xóa toàn bộ bản ghi giờ và nhật ký phản tư trên thiết bị này? Ngân sách đã đặt được giữ lại. Thao tác này không thể hoàn tác.",
                        "Delete all time records and daily reviews on this device? Saved budgets are kept. This cannot be undone."
                    ),
                    fontSize = 12.sp,
                    color = WalletMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onDismiss()
                        onClearAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WalletDangerSolid, contentColor = Color.White)
                ) {
                    Text(tr("Xóa toàn bộ", "Delete all"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(tr("Hủy", "Cancel"), color = WalletMuted) }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = { Text(tr("Dữ liệu & sao lưu", "Data & backup"), fontWeight = FontWeight.ExtraBold, color = WalletInk) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DataActionRow(
                    title = tr("Xuất JSON", "Export JSON"),
                    subtitle = tr("Lưu bản sao dữ liệu ra tệp", "Save a backup copy to file")
                ) {
                    onDismiss()
                    onExportJson()
                }
                DataActionRow(
                    title = tr("Nhập / khôi phục JSON", "Import / restore JSON"),
                    subtitle = tr("Gộp an toàn hoặc khôi phục từ tệp sao lưu", "Safely merge or restore from backup")
                ) {
                    onDismiss()
                    onImportJson()
                }
                DataActionRow(
                    title = tr("Nạp dữ liệu mẫu", "Load sample data"),
                    subtitle = tr("Thêm dữ liệu thử để xem giao diện", "Add sample entries to explore the app")
                ) {
                    onDismiss()
                    onLoadSampleData()
                }
                DataActionRow(
                    title = tr("Xóa toàn bộ bản ghi", "Delete all records"),
                    subtitle = tr("Giữ lại ngân sách · không thể hoàn tác", "Keeps budgets · cannot be undone"),
                    danger = true
                ) { confirmClear = true }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Đóng", "Close"), fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
private fun DataActionRow(title: String, subtitle: String, danger: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (danger) WalletDangerBg else WalletSoftNeutral)
            .walletClickable(onClickLabel = title, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (danger) WalletDangerText else WalletInk
        )
        Text(text = subtitle, fontSize = 12.sp, color = WalletMuted, modifier = Modifier.padding(top = 2.dp))
    }
}
