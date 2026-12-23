package com.origaminotes.app.files

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContract
import java.io.OutputStream

/** Asks where to save a new file. Unlike the stock contract, its type is given with each request. */
class CreateFile : ActivityResultContract<CreateFile.Request, Uri?>() {
    data class Request(val name: String, val type: String)

    override fun createIntent(context: Context, input: Request): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(input.type).putExtra(Intent.EXTRA_TITLE, input.name)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = intent.takeIf { resultCode == Activity.RESULT_OK }?.data

    companion object {
        /** `.oaf` has no type phones know; as plain bytes the name is kept exactly as given. */
        const val BYTES = "application/octet-stream"

        /** Writes [uri]. A file that could not be finished is deleted: half a backup looks like one. */
        suspend fun write(context: Context, uri: Uri, block: suspend (OutputStream) -> Unit) {
            try {
                (context.contentResolver.openOutputStream(uri, "wt") ?: error("$uri cannot be written")).buffered().use { block(it) }
            } catch (e: Exception) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                throw e
            }
        }
    }
}
