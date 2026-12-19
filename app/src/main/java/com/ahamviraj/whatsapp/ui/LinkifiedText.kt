package com.ahamviraj.whatsapp.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import com.ahamviraj.whatsapp.ui.theme.Green

private val UrlPattern = Regex("""(?i)\b(?:https?://|www\.)[^\s<>"']+""")
private val TrailingPunctuation = setOf(
    '.', ',', ';', ':', '!', '?', ')', ']', '}', '\'', '"'
)

internal fun findLinks(text: String): List<String> {
    val result = mutableListOf<String>()
    UrlPattern.findAll(text).forEach { match ->
        var end = match.range.last + 1
        var candidate = text.substring(match.range.first, end)
        while (candidate.isNotEmpty() && candidate.last() in TrailingPunctuation) {
            candidate = candidate.dropLast(1)
            end -= 1
        }
        if (candidate.isNotBlank() && !result.contains(candidate)) {
            result += candidate
        }
    }
    return result
}

internal fun linkLaunchUrl(link: String): String =
    if (link.startsWith("www.", ignoreCase = true)) "https://$link" else link

@Composable
internal fun LinkifiedText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null
) {
    val context = LocalContext.current
    var pendingUrl by remember { mutableStateOf<String?>(null) }
    val annotated = remember(text) {
        linkifyText(text) { pendingUrl = it }
    }
    Text(
        text = annotated,
        modifier = modifier,
        style = style.copy(color = color),
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign
    )
    val url = pendingUrl
    if (url != null) {
        AlertDialog(
            onDismissRequest = { pendingUrl = null },
            title = {
                Text(
                    text = "Open external link?",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = "$url\n\nThis will leave Whats Vi and open your browser.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingUrl = null
                        openExternalLink(context, linkLaunchUrl(url))
                    }
                ) {
                    Text("Open")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                            as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("link", url))
                        Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                        pendingUrl = null
                    }
                ) {
                    Text("Copy link")
                }
            }
        )
    }
}

private fun linkifyText(
    text: String,
    onLinkClick: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    UrlPattern.findAll(text).forEach { match ->
        val start = match.range.first
        var end = match.range.last + 1
        var url = text.substring(start, end)
        while (url.isNotEmpty() && url.last() in TrailingPunctuation) {
            url = url.dropLast(1)
            end -= 1
        }
        if (url.isBlank()) return@forEach
        if (start > cursor) {
            append(text.substring(cursor, start))
        }
        val link = LinkAnnotation.Clickable(
            tag = url,
            styles = TextLinkStyles(
                style = SpanStyle(
                    color = Green,
                    textDecoration = TextDecoration.Underline
                )
            ),
            linkInteractionListener = {
                onLinkClick(url)
            }
        )
        withLink(link) {
            append(url)
        }
        cursor = end
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

private fun openExternalLink(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
    } catch (_: Throwable) {
        Toast.makeText(context, "Could not open link", Toast.LENGTH_SHORT).show()
    }
}
