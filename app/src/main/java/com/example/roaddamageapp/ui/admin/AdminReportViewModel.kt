package com.example.roaddamageapp.ui.admin

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.model.ExportRequest
import com.example.roaddamageapp.data.model.ReportRequest
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.util.UserSession
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class AdminReportState(
    val loading: Boolean = false,
    val exportLoading: Boolean = false,
    val reportText: String = "",
    val reportReady: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    val exportMessage: String? = null,
    val fromMs: Long = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis,
    val toMs: Long = System.currentTimeMillis(),
    val damageTypeFilter: String? = null,
    val includeAi: Boolean = true
)

@HiltViewModel
class AdminReportViewModel @Inject constructor(
    private val apiService: ApiService,
    private val userSession: UserSession,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(AdminReportState())
    val state = _state.asStateFlow()

    fun setDateRange(fromMs: Long, toMs: Long) {
        _state.update { it.copy(fromMs = fromMs, toMs = toMs) }
    }

    fun setDamageTypeFilter(type: String?) {
        _state.update { it.copy(damageTypeFilter = type) }
    }

    fun setIncludeAi(include: Boolean) {
        _state.update { it.copy(includeAi = include) }
    }

    fun generateReport() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, reportReady = false, successMessage = null) }
            try {
                val s = _state.value
                val response = apiService.adminGenerateReport(
                    ReportRequest(
                        fromMs      = s.fromMs,
                        toMs        = s.toMs,
                        damageType  = s.damageTypeFilter,
                        includeAi   = s.includeAi
                    )
                )
                _state.update { it.copy(
                    loading        = false,
                    reportText     = response.reportText,
                    reportReady    = true,
                    successMessage = "Report generated successfully. Ready to export."
                ) }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Failed to generate report") }
            }
        }
    }

    fun clearSuccessMessage() = _state.update { it.copy(successMessage = null) }

    fun exportReport(format: String) {
        viewModelScope.launch {
            _state.update { it.copy(exportLoading = true, exportMessage = null, error = null) }
            try {
                val s = _state.value
                val body = apiService.adminExportReport(
                    ExportRequest(
                        fromMs     = s.fromMs,
                        toMs       = s.toMs,
                        format     = format,
                        damageType = s.damageTypeFilter,
                        reportText = s.reportText
                    )
                )
                val bytes = body.bytes()
                val mimeType  = "application/pdf"
                val extension = "pdf"
                val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.getDefault()).format(Date())
                val userName  = (userSession.userFirstName.ifBlank { userSession.userName })
                    .replace(" ", "_")
                    .ifBlank { "Admin" }
                val fileName  = "RoadDamageReport_${userName}_$timestamp.$extension"

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, mimeType)
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    uri?.let { context.contentResolver.openOutputStream(it)?.use { os -> os.write(bytes) } }
                }
                _state.update { it.copy(exportLoading = false, exportMessage = "Saved to Downloads: $fileName") }
            } catch (e: Exception) {
                _state.update { it.copy(exportLoading = false, error = e.message ?: "Export failed") }
            }
        }
    }

    fun clearExportMessage() = _state.update { it.copy(exportMessage = null) }
}
