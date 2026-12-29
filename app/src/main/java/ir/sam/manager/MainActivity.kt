
package ir.sam.manager

import android.app.Activity
import android.os.Bundle
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import android.provider.DocumentsContract
import android.provider.OpenableColumns

class MainActivity : Activity() {

    private var selectedFile: Uri? = null
    private var selectedFolder: Uri? = null
    private lateinit var status: TextView
    private lateinit var fileName: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUI()
    }

    private fun buildUI() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.rgb(11, 15, 20))
        }

        fun text(value: String, size: Float): TextView {
            return TextView(this).apply {
                this.text = value
                textSize = size
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setPadding(8, 15, 8, 15)
            }
        }

        fun button(value: String, action: () -> Unit) {
            root.addView(Button(this).apply {
                text = value
                setOnClickListener { action() }
            })
        }

        root.addView(text("SAM FILE MANAGER", 25f))
        root.addView(text("مدیریت محمد سام", 19f))

        fileName = text("فایلی انتخاب نشده", 14f)
        root.addView(fileName)

        status = text("Android ${Build.VERSION.RELEASE} | آماده", 14f)
        root.addView(status)

        button("انتخاب فایل 7Z") {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "application/x-7z-compressed"
                addCategory(Intent.CATEGORY_OPENABLE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(intent, 10)
        }

        button("انتخاب پوشه مجاز") {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            intent.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
            startActivityForResult(intent, 20)
        }

        button("روشن | انتقال") {
            transfer()
        }

        button("خاموش | بازگردانی") {
            status.text =
                "برای بازگردانی، نسخه پشتیبان معتبر لازم است."
        }

        setContentView(root)
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode != RESULT_OK || data?.data == null) return

        val uri = data.data!!

        try {
            when (requestCode) {
                10 -> {
                    val name = getName(uri)

                    if (!name.endsWith(".7z", true)) {
                        throw Exception("فقط فایل 7Z مجاز است")
                    }

                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )

                    selectedFile = uri
                    fileName.text = name
                }

                20 -> {
                    val flags = data.flags and (
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )

                    contentResolver.takePersistableUriPermission(
                        uri, flags
                    )

                    selectedFolder = uri
                    status.text = "پوشه انتخاب شد"
                }
            }
        } catch (e: Exception) {
            status.text = "خطا: ${e.message}"
        }
    }

    private fun getName(uri: Uri): String {
        var name = ""

        contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null, null, null
        )?.use {
            if (it.moveToFirst()) {
                name = it.getString(0) ?: ""
            }
        }

        return name
    }

    private fun transfer() {
        try {
            val source = selectedFile
                ?: throw Exception("ابتدا فایل را انتخاب کن")

            val folder = selectedFolder
                ?: throw Exception("ابتدا پوشه مقصد را انتخاب کن")

            val name = getName(source)

            if (!name.endsWith(".7z", true)) {
                throw Exception("فرمت فایل معتبر نیست")
            }

            val parent = DocumentsContract.getTreeDocumentId(folder)

            val destination = DocumentsContract.createDocument(
                contentResolver,
                DocumentsContract.buildDocumentUriUsingTree(
                    folder, parent
                ),
                "application/x-7z-compressed",
                name
            ) ?: throw Exception("ساخت فایل مقصد ناموفق بود")

            try {
                contentResolver.openInputStream(source).use { input ->
                    requireNotNull(input) {
                        "خواندن فایل ممکن نیست"
                    }

                    contentResolver.openOutputStream(destination).use {
                        requireNotNull(it) {
                            "نوشتن در پوشه مقصد مجاز نیست"
                        }
                        input.copyTo(it)
                    }
                }
            } catch (e: Exception) {
                DocumentsContract.deleteDocument(
                    contentResolver, destination
                )
                throw e
            }

            status.text = "انتقال فایل موفق بود"

        } catch (e: Exception) {
            status.text = "خطا: ${e.message}"
        }
    }
}
