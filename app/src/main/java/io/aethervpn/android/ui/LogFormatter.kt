package io.aethervpn.android.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.core.content.ContextCompat
import io.aethervpn.android.R

object LogFormatter {
    private val TAG_REGEX = Regex("""^(\d{2}:\d{2}:\d{2})\s+\[([^\]]+)\]\s*(.*)$""")

    enum class LogSeverity {
        NORMAL,
        ERROR,
        SUCCESS
    }

    fun classifySeverity(body: String): LogSeverity {
        val isBenignPsiphonNotice =
            (body.contains("psiphon.boltdb", ignoreCase = true) &&
                body.contains("old path does not exist", ignoreCase = true)) ||
                body.contains("socks5ReadCommand: EOF", ignoreCase = true) ||
                body.contains("socks5ReadAuthMethods: EOF", ignoreCase = true) ||
                (body.contains("SOCKS proxy accept error", ignoreCase = true) &&
                    body.contains("EOF", ignoreCase = true))

        if (isBenignPsiphonNotice) {
            return LogSeverity.NORMAL
        }

        return when {
            body.contains("Error", ignoreCase = true) ||
                body.contains("fail", ignoreCase = true) ||
                body.contains("Exception", ignoreCase = true) ||
                body.contains("cannot locate symbol", ignoreCase = true) ||
                body.contains("no valid data from peer", ignoreCase = true) ||
                body.contains("connection refused", ignoreCase = true) -> LogSeverity.ERROR

            body.contains("Connected", ignoreCase = true) ||
                body.contains("Ready", ignoreCase = true) ||
                body.contains("verified", ignoreCase = true) ||
                body.contains("success", ignoreCase = true) -> LogSeverity.SUCCESS

            else -> LogSeverity.NORMAL
        }
    }

    /**
     * Returns a concise troubleshooting hint for known Aether v2.5.0 failure signatures
     * observed on restrictive mobile networks (e.g., stale WireGuard endpoint or refused peer).
     */
    fun diagnosticHint(body: String): String? = when {
        body.contains("no valid data from peer", ignoreCase = true) ->
            "Hint: WireGuard peer went silent — tap 'Clear cached endpoint' or switch to GOOL (WireGuard over MASQUE)."
        body.contains("os error 111", ignoreCase = true) ||
            body.contains("connection refused", ignoreCase = true) ->
            "Hint: Peer refused connection (os error 111) — clear cached endpoint, verify local port/proxy, or try MASQUE/GOOL."
        else -> null
    }

    fun formatLine(context: Context, line: String): CharSequence {
        val colorTimestamp = ContextCompat.getColor(context, R.color.log_timestamp)
        val colorTagAether = ContextCompat.getColor(context, R.color.log_tag_aether)
        val colorTagPsiphon = ContextCompat.getColor(context, R.color.log_tag_psiphon)
        val colorTagSingBox = ContextCompat.getColor(context, R.color.log_tag_singbox)
        val colorTagTunnel = ContextCompat.getColor(context, R.color.log_tag_tunnel)
        val colorTagSystem = ContextCompat.getColor(context, R.color.log_tag_system)
        val colorTagOther = ContextCompat.getColor(context, R.color.log_tag_other)
        val colorError = ContextCompat.getColor(context, R.color.log_error)
        val colorSuccess = ContextCompat.getColor(context, R.color.log_success)
        val colorText = ContextCompat.getColor(context, R.color.log_text)

        val builder = SpannableStringBuilder()
        val match = TAG_REGEX.find(line)
        if (match != null) {
            val (timestamp, tag, body) = match.destructured

            // 1. Timestamp (muted monospace)
            val tsStart = builder.length
            builder.append(timestamp)
            builder.setSpan(
                ForegroundColorSpan(colorTimestamp),
                tsStart,
                builder.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )

            builder.append(' ')

            // 2. Tag (pill badge with bold category color + subtle tinted background)
            val tagStart = builder.length
            builder.append(" [$tag] ")
            val tagColor = when {
                tag.equals("Aether", ignoreCase = true) -> colorTagAether
                tag.equals("Psiphon", ignoreCase = true) -> colorTagPsiphon
                tag.equals("SingBox", ignoreCase = true) -> colorTagSingBox
                tag.equals("Tunnel", ignoreCase = true) || tag.equals("VPN", ignoreCase = true) -> colorTagTunnel
                tag.equals("System", ignoreCase = true) || tag.equals("Net", ignoreCase = true) || tag.equals("Network", ignoreCase = true) -> colorTagSystem
                tag.contains("Native", ignoreCase = true) || tag.contains("JNI", ignoreCase = true) -> colorTagAether
                else -> colorTagOther
            }
            val pillBg = Color.argb(38, Color.red(tagColor), Color.green(tagColor), Color.blue(tagColor))
            builder.setSpan(
                BackgroundColorSpan(pillBg),
                tagStart,
                builder.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            builder.setSpan(
                ForegroundColorSpan(tagColor),
                tagStart,
                builder.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            builder.setSpan(
                StyleSpan(Typeface.BOLD),
                tagStart,
                builder.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )

            builder.append(' ')

            // 3. Message Body (color-coded by severity)
            val bodyStart = builder.length
            builder.append(body)
            diagnosticHint(body)?.let { hint ->
                builder.append("  → ")
                builder.append(hint)
            }
            val bodyColor = when (classifySeverity(body)) {
                LogSeverity.ERROR -> colorError
                LogSeverity.SUCCESS -> colorSuccess
                LogSeverity.NORMAL -> colorText
            }
            builder.setSpan(
                ForegroundColorSpan(bodyColor),
                bodyStart,
                builder.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        } else {
            val start = builder.length
            builder.append(line)
            val color = if (classifySeverity(line) == LogSeverity.ERROR) {
                colorError
            } else {
                colorText
            }
            builder.setSpan(
                ForegroundColorSpan(color),
                start,
                builder.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        return builder
    }

    fun format(context: Context, lines: List<String>): CharSequence {
        if (lines.isEmpty()) {
            return "No diagnostic events yet."
        }
        val builder = SpannableStringBuilder()
        lines.forEachIndexed { index, line ->
            if (index > 0) {
                builder.append('\n')
            }
            builder.append(formatLine(context, line))
        }
        return builder
    }
}
