package ua.kpi.pw06.task24

import androidx.core.content.FileProvider

/** Own subclass so the manifest entry does not clash with a FileProvider declared for another task. */
class ReportFileProvider : FileProvider()
