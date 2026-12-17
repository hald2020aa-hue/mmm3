package com.nn7.grabit

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast

/** An independent opt-in system share target. No WebView or format probing before enqueuing. */
class InstantShareActivity : Activity() {
    private var handled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) { handled = true; finish() }
    }

    override fun onPostResume() {
        super.onPostResume()
        if (handled || isFinishing) return
        handled = true
        if (!enabled(this) || intent.action !in setOf(Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)) {
            finish()
            return
        }
        val urls = ShareIntent.urls(intent)
        if (urls.isEmpty()) {
            Toast.makeText(this, R.string.instant_missing_link, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        val option = Share.defaultOption(Prefs.defaultKind, Prefs.videoHeight, Prefs.audioFormat)
        var added = 0
        var rejected = 0
        for (url in urls) {
            try {
                if (!Jobs.enqueue(url, option).duplicate) added++
            } catch (_: Exception) { rejected++ }
        }
        // Start the existing foreground service before dismissing this activity.
        if (Jobs.activeCount() > 0) KeepAliveService.update(this, Jobs.activeCount())
        val msg = when {
            added > 0 -> resources.getQuantityString(R.plurals.instant_queued, added, added)
            rejected > 0 -> getString(R.string.instant_queue_failed)
            else -> getString(R.string.instant_already_queued)
        }
        val status = if (added > 0 && rejected > 0) "$msg، " + getString(R.string.instant_some_failed) else msg
        Toast.makeText(this, status, Toast.LENGTH_SHORT).show()
        finish()
    }

    companion object {
        private fun component(ctx: Context) = ComponentName(ctx, InstantShareActivity::class.java)

        fun enabled(ctx: Context): Boolean =
            ctx.packageManager.getComponentEnabledSetting(component(ctx)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

        fun setEnabled(ctx: Context, enabled: Boolean) {
            ctx.packageManager.setComponentEnabledSetting(component(ctx),
                if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP)
        }
    }
}

internal object ShareIntent {
    /** كل الروابط الصالحة في الـIntent: EXTRA_TEXT/SUBJECT/ClipData/data/SEND_MULTIPLE، بلا تكرار. */
    fun urls(i: Intent): List<String> {
        val texts = ArrayList<CharSequence?>()
        try { texts.add(i.getCharSequenceExtra(Intent.EXTRA_TEXT)) } catch (_: Exception) {}
        try { i.getCharSequenceArrayListExtra(Intent.EXTRA_TEXT)?.let { texts.addAll(it) } } catch (_: Exception) {}
        try { texts.add(i.getCharSequenceExtra(Intent.EXTRA_SUBJECT)) } catch (_: Exception) {}
        try { texts.add(i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)) } catch (_: Exception) {}
        texts.add(i.dataString)
        i.clipData?.let { cd ->
            for (k in 0 until cd.itemCount) {
                val item = cd.getItemAt(k)
                texts.add(item.text)
                texts.add(item.uri?.toString())
            }
        }
        return Share.extractUrls(texts)
    }

}
