package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import androidx.print.PrintHelper
import com.example.data.local.SchoolConfig
import com.example.data.local.StudentEntity
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrUtils {

    fun generateQrBitmap(content: String, sizePx: Int = 420): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1
        )
        val bitMatrix = QRCodeWriter().encode(
            content,
            BarcodeFormat.QR_CODE,
            sizePx,
            sizePx,
            hints
        )
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (bitMatrix[x, y]) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    fun renderStudentIdCardBitmap(
        student: StudentEntity,
        school: SchoolConfig
    ): Bitmap {
        val width = 760
        val height = 460
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Outer card background
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#CBD5E1".toColorInt()
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(RectF(8f, 8f, width - 8f, height - 8f), 28f, 28f, borderPaint)

        // Top header bar
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#0F172A".toColorInt()
        }
        canvas.drawRoundRect(RectF(8f, 8f, width - 8f, 118f), 28f, 28f, headerPaint)
        canvas.drawRect(8f, 70f, width - 8f, 118f, headerPaint)

        // Accent strip
        val accentPaint = Paint().apply {
            color = "#F59E0B".toColorInt()
        }
        canvas.drawRect(8f, 114f, width - 8f, 122f, accentPaint)

        val schoolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(school.name.take(28), 32f, 64f, schoolPaint)

        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FCD34D")
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("CODE: ${school.code}  •  GATE PASS", 32f, 98f, codePaint)

        // Student info
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#64748B".toColorInt()
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#0F172A".toColorInt()
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#334155".toColorInt()
            textSize = 21f
        }

        canvas.drawText("STUDENT", 32f, 168f, labelPaint)
        canvas.drawText(student.name.take(24), 32f, 202f, valuePaint)

        canvas.drawText("ID & CLASS", 32f, 250f, labelPaint)
        canvas.drawText("${student.id}  •  ${student.className}", 32f, 284f, subPaint)

        canvas.drawText("GUARDIAN ALERT", 32f, 334f, labelPaint)
        canvas.drawText(student.parentName.take(26), 32f, 366f, subPaint)
        canvas.drawText(student.parentPhone, 32f, 398f, subPaint)

        // QR Box on the right
        val qrSize = 240
        val qrBitmap = generateQrBitmap(student.id, qrSize)
        val qrLeft = width - qrSize - 40f
        val qrTop = 152f
        val qrFramePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#E2E8F0".toColorInt()
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(
            RectF(qrLeft - 12f, qrTop - 12f, qrLeft + qrSize + 12f, qrTop + qrSize + 12f),
            16f,
            16f,
            qrFramePaint
        )
        canvas.drawBitmap(qrBitmap, qrLeft, qrTop, null)

        val scanHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#475569".toColorInt()
            textSize = 16f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(student.id, qrLeft + qrSize / 2f, qrTop + qrSize + 36f, scanHintPaint)

        return bitmap
    }

    fun printStudentCard(context: Context, student: StudentEntity, school: SchoolConfig) {
        val cardBitmap = renderStudentIdCardBitmap(student, school)
        val printHelper = PrintHelper(context).apply {
            scaleMode = PrintHelper.SCALE_MODE_FIT
        }
        printHelper.printBitmap("${student.id}_${student.name}_QR_Card", cardBitmap)
    }

    fun printAllStudentCards(context: Context, students: List<StudentEntity>, school: SchoolConfig) {
        if (students.isEmpty()) return
        // Render 2-column A4-proportioned sheet (up to 6 cards per sheet or full grid)
        val cols = 2
        val cardW = 760
        val cardH = 460
        val pad = 36
        val rows = ((students.size + cols - 1) / cols).coerceAtLeast(1)
        val sheetW = cols * cardW + (cols + 1) * pad
        val sheetH = rows * cardH + (rows + 1) * pad

        val sheet = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.WHITE)

        students.forEachIndexed { index, student ->
            val col = index % cols
            val row = index / cols
            val left = pad + col * (cardW + pad)
            val top = pad + row * (cardH + pad)
            val card = renderStudentIdCardBitmap(student, school)
            canvas.drawBitmap(card, left.toFloat(), top.toFloat(), null)
        }

        val printHelper = PrintHelper(context).apply {
            scaleMode = PrintHelper.SCALE_MODE_FIT
        }
        printHelper.printBitmap("${school.code}_All_Student_QR_Cards", sheet)
    }

    fun sendSmsIntent(context: Context, phone: String, message: String) {
        val cleanPhone = phone.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = "smsto:$cleanPhone".toUri()
            putExtra("sms_body", message)
        }
        runCatching { context.startActivity(intent) }
    }

    fun dialPhoneIntent(context: Context, phone: String) {
        val cleanPhone = phone.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = "tel:$cleanPhone".toUri()
        }
        runCatching { context.startActivity(intent) }
    }

    fun shareTextIntent(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, subject))
        }
    }
}
