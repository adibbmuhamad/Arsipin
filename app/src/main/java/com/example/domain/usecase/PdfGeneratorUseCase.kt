package com.example.domain.usecase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.data.model.ScannedPage
import com.example.domain.model.Document
import com.example.domain.model.PaperSize
import com.example.domain.model.PdfQuality
import com.example.util.FileUtils
import com.example.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class PdfGeneratorUseCase(private val context: Context) {

    suspend fun generatePdf(
        docName: String,
        pages: List<ScannedPage>,
        paperSize: PaperSize = PaperSize.A4,
        quality: PdfQuality = PdfQuality.MEDIUM,
        customFolderPath: String = "Arsipin"
    ): Result<Document> = withContext(Dispatchers.IO) {
        try {
            if (pages.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Halaman dokumen tidak boleh kosong."))
            }

            val cleanDocName = if (docName.endsWith(".pdf", ignoreCase = true)) {
                docName.dropLast(4)
            } else docName.ifBlank { "Scan_${System.currentTimeMillis()}" }

            val docsDir = FileUtils.getDocumentsDirectory(context, customFolderPath)
            val pdfFile = File(docsDir, "$cleanDocName.pdf")

            val pdfDocument = PdfDocument()

            pages.forEachIndexed { index, page ->
                val originalBitmap = ImageUtils.loadBitmapFromFile(page.originalImagePath)
                    ?: return@withContext Result.failure(IllegalStateException("Gagal memuat gambar halaman ${index + 1}"))

                val transformedBitmap = ImageUtils.applyImageTransformations(
                    sourceBitmap = originalBitmap,
                    rotationDegrees = page.rotationDegrees,
                    cropRect = page.cropRect,
                    brightness = page.brightness,
                    contrast = page.contrast,
                    filter = page.filter
                )

                val pageInfo = PdfDocument.PageInfo.Builder(paperSize.widthPt, paperSize.heightPt, index + 1).create()
                val pdfPage = pdfDocument.startPage(pageInfo)
                val canvas = pdfPage.canvas

                // Fill white background
                canvas.drawColor(Color.WHITE)

                // Calculate aspect ratio scale to fit inside page margin
                val marginPt = 16f
                val destWidth = paperSize.widthPt - (marginPt * 2)
                val destHeight = paperSize.heightPt - (marginPt * 2)

                val scale = Math.min(destWidth / transformedBitmap.width, destHeight / transformedBitmap.height)
                val scaledWidth = (transformedBitmap.width * scale).toInt()
                val scaledHeight = (transformedBitmap.height * scale).toInt()

                val left = (paperSize.widthPt - scaledWidth) / 2
                val top = (paperSize.heightPt - scaledHeight) / 2

                val srcRect = Rect(0, 0, transformedBitmap.width, transformedBitmap.height)
                val destRect = Rect(left, top, left + scaledWidth, top + scaledHeight)

                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(transformedBitmap, srcRect, destRect, paint)

                pdfDocument.finishPage(pdfPage)
            }

            FileOutputStream(pdfFile).use { out ->
                pdfDocument.writeTo(out)
            }
            pdfDocument.close()

            // Generate thumbnail from first page
            val thumbFile = generatePdfThumbnail(pdfFile, cleanDocName)

            val newDocument = Document(
                id = 0,
                name = cleanDocName,
                dateCreated = System.currentTimeMillis(),
                pageCount = pages.size,
                fileSize = pdfFile.length(),
                filePath = pdfFile.absolutePath,
                thumbnailPath = thumbFile?.absolutePath ?: pages.first().processedImagePath
            )

            Result.success(newDocument)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    private fun generatePdfThumbnail(pdfFile: File, docName: String): File? {
        return try {
            val fileDescriptor = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val pdfRenderer = PdfRenderer(fileDescriptor)

            if (pdfRenderer.pageCount > 0) {
                val page = pdfRenderer.openPage(0)
                val bitmap = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                pdfRenderer.close()
                fileDescriptor.close()

                val thumbDir = File(context.filesDir, "thumbnails")
                if (!thumbDir.exists()) thumbDir.mkdirs()

                val thumbFile = File(thumbDir, "thumb_${docName}_${System.currentTimeMillis()}.jpg")
                FileOutputStream(thumbFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                thumbFile
            } else {
                pdfRenderer.close()
                fileDescriptor.close()
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
