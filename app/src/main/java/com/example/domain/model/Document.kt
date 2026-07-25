package com.example.domain.model

data class Document(
    val id: Long = 0,
    val name: String,
    val dateCreated: Long,
    val pageCount: Int,
    val fileSize: Long,
    val filePath: String,
    val thumbnailPath: String
)

enum class SortOrder {
    NEWEST,
    OLDEST,
    NAME_ASC,
    NAME_DESC,
    SIZE_DESC
}

enum class ImageFilter {
    ORIGINAL,
    BLACK_AND_WHITE,
    GRAYSCALE,
    MAGIC_COLOR
}

enum class PaperSize(val displayName: String, val widthPt: Int, val heightPt: Int) {
    A4("A4 (595 x 842 pt)", 595, 842),
    LETTER("Letter (612 x 792 pt)", 612, 792),
    LEGAL("Legal (612 x 1008 pt)", 612, 1008)
}

enum class PdfQuality(val displayName: String, val compressionQuality: Int) {
    HIGH("Tinggi (Kualitas Asli)", 90),
    MEDIUM("Sedang (Seimbang)", 70),
    LOW("Rendah (Ukuran Kecil)", 50)
}

data class AppSettings(
    val isDarkMode: Boolean = false,
    val pdfQuality: PdfQuality = PdfQuality.MEDIUM,
    val paperSize: PaperSize = PaperSize.A4,
    val autoEdgeDetect: Boolean = true,
    val customFolderPath: String = "Arsipin"
)
