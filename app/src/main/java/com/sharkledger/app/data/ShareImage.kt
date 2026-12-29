package com.sharkledger.app.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

/** 把生成的账单卡片存进相册（Q+）或应用图片目录（旧系统），并唤起系统分享。 */
object ShareImage {

    fun save(context: Context, name: String, bmp: Bitmap): Uri? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            var inserted: Uri? = null
            return try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SharkLedger")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
                inserted = uri
                val stream = resolver.openOutputStream(uri)
                    ?: run {
                        runCatching { resolver.delete(uri, null, null) }
                        return null
                    }
                val ok = stream.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (!ok) {
                    runCatching { resolver.delete(uri, null, null) }
                    return null
                }
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
                uri
            } catch (e: Exception) {
                inserted?.let { runCatching { resolver.delete(it, null, null) } }
                null
            }
        } else {
            return try {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "SharkLedger")
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, name)
                val ok = file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (!ok) {
                    runCatching { file.delete() }
                    return null
                }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } catch (e: Exception) {
                null
            }
        }
    }

    fun share(context: Context, uri: Uri, title: String = "分享账单") {
        Security.suppressNextLock()
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
