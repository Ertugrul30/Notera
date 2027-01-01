package com.inknote.app.model

/**
 * Geri Al (Undo) ve Yinele (Redo) geçmiş yığınında saklanan atomik tuval işlemleri.
 *
 * Her işlem tersine çevrilebilir (reversible) tasarlandığı için çizim, silme, temizleme,
 * el yazısını metne dönüştürme ve metin bloğu düzenleme işlemlerinin tamamı Undo/Redo destekler.
 */
sealed interface CanvasAction {

    /** Tuvale yeni bir vuruş eklendi. */
    data class AddStroke(val stroke: DrawingStroke) : CanvasAction

    /**
     * Vuruş Silgisi ile bir veya daha fazla vuruş silindi.
     */
    data class EraseStrokes(
        val removedStrokes: List<IndexedStroke>
    ) : CanvasAction

    /**
     * Evrensel Silgi ile tek bir silme hareketinde silinen tüm tuval öğeleri
     * (vuruşlar, metin blokları, şekiller, çıkartmalar, fotoğraflar) tek adımda Geri Alınabilir.
     */
    data class EraseUniversal(
        val removedStrokes: List<IndexedStroke> = emptyList(),
        val removedTextBlocks: List<ConvertedTextBlock> = emptyList(),
        val removedShapes: List<NoteShape> = emptyList(),
        val removedStickers: List<NoteSticker> = emptyList(),
        val removedImages: List<NoteImage> = emptyList()
    ) : CanvasAction

    /**
     * El yazısı vuruşları ML Kit ile tanınıp [ConvertedTextBlock] olarak tuvale yerleştirildi.
     * Geri Al yapıldığında metin bloğu kaldırılır ve eski el yazısı vuruşları tam eski sırasıyla geri döner.
     */
    data class ConvertToText(
        val removedStrokes: List<IndexedStroke>,
        val addedBlock: ConvertedTextBlock
    ) : CanvasAction

    /**
     * Birden fazla mekansal el yazısı kümesi tek bir dönüştürme adımında kendi konumlarına
     * [ConvertedTextBlock] olarak yerleştirildi. Tek Geri Al tüm blokları kaldırıp vuruşları geri döndürür.
     */
    data class ConvertToTextBatch(
        val removedStrokes: List<IndexedStroke>,
        val addedBlocks: List<ConvertedTextBlock>
    ) : CanvasAction

    /** Bir metin bloğunun içeriği klavyeyle düzenlendi. */
    data class EditTextBlock(
        val blockId: String,
        val previousText: String,
        val newText: String
    ) : CanvasAction

    /** Bir metin bloğu tuval üzerinde sürüklenerek taşındı. */
    data class MoveTextBlock(
        val blockId: String,
        val previousX: Float,
        val previousY: Float,
        val newX: Float,
        val newY: Float
    ) : CanvasAction

    /** Bir metin bloğu silindi. */
    data class DeleteTextBlock(
        val index: Int,
        val block: ConvertedTextBlock
    ) : CanvasAction

    /** Tuvale yeni bir çıkartma eklendi veya çoğaltıldı. */
    data class AddSticker(val sticker: NoteSticker) : CanvasAction

    /** Bir çıkartma silindi. */
    data class DeleteSticker(
        val index: Int,
        val sticker: NoteSticker
    ) : CanvasAction

    /** Tuvale yeni bir çalışma bandı (Tape) eklendi. */
    data class AddTape(val tape: NoteTape) : CanvasAction

    /** Bir çalışma bandı silindi. */
    data class DeleteTape(val tape: NoteTape) : CanvasAction

    /** Kısmi Silgi (gerçek silgi) ile çizgilerin veya fonta çevrilmiş metnin bir bölümü silindi. */
    data class PrecisionErase(
        val beforeStrokes: List<DrawingStroke>,
        val afterStrokes: List<DrawingStroke>,
        val beforeTextBlocks: List<ConvertedTextBlock>? = null,
        val afterTextBlocks: List<ConvertedTextBlock>? = null
    ) : CanvasAction

    /** Tüm tuval (el yazıları ve dönüştürülmüş metinler) temizlendi. */
    data class ClearCanvas(
        val previousStrokes: List<DrawingStroke>,
        val previousTextBlocks: List<ConvertedTextBlock>
    ) : CanvasAction
}

/**
 * Silinen veya dönüştürülen bir vuruşun listedeki orijinal sırasını koruyan yardımcı model.
 */
data class IndexedStroke(
    val index: Int,
    val stroke: DrawingStroke
)
