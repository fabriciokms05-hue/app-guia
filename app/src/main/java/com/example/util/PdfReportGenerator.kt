package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.ServiceOrder
import java.io.File
import java.io.FileOutputStream

object PdfReportGenerator {

    fun generateAndShareServiceOrderPdf(context: Context, order: ServiceOrder): Result<Uri> {
        return try {
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeOrderCode = order.orderNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(reportsDir, "Laudo_${safeOrderCode}.pdf")

            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            drawReportPage(page.canvas, order)
            document.finishPage(page)

            FileOutputStream(file).use { out ->
                document.writeTo(out)
            }
            document.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Laudo Técnico FS Diagnóstico - ${order.orderNumber}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Segue o laudo técnico da ordem de serviço ${order.orderNumber} (${order.vehicleLabel})."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Compartilhar Laudo PDF")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)

            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawReportPage(canvas: Canvas, order: ServiceOrder) {
        val margin = 36f
        val contentWidth = 595f - (margin * 2)

        val headerBgPaint = Paint().apply { color = Color.parseColor("#0F172A") }
        val accentPaint = Paint().apply { color = Color.parseColor("#00B4D8") }
        val cardBgPaint = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#7DD3FC")
            textSize = 11f
            isAntiAlias = true
        }
        val sectionTitlePaint = Paint().apply {
            color = Color.parseColor("#0284C7")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyTextPaint = TextPaint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            isAntiAlias = true
        }

        // Top Brand Header
        canvas.drawRect(0f, 0f, 595f, 92f, headerBgPaint)
        canvas.drawRect(0f, 88f, 595f, 92f, accentPaint)
        canvas.drawText("FS DIAGNÓSTICO • LAUDO TÉCNICO DIGITAL", margin, 40f, titlePaint)
        canvas.drawText(
            "Ordem de Serviço: ${order.orderNumber}   |   Status: ${order.parsedStatus.labelPt}",
            margin,
            64f,
            subtitlePaint
        )

        var y = 114f

        // Client & Vehicle Card
        canvas.drawRoundRect(margin, y, 595f - margin, y + 96f, 8f, 8f, cardBgPaint)
        canvas.drawRoundRect(margin, y, 595f - margin, y + 96f, 8f, 8f, borderPaint)
        canvas.drawText("IDENTIFICAÇÃO DO CLIENTE E VEÍCULO", margin + 12f, y + 20f, sectionTitlePaint)
        canvas.drawText("Cliente: ${order.customerName}", margin + 12f, y + 40f, bodyTextPaint)
        if (order.customerPhone.isNotBlank()) {
            canvas.drawText("Telefone: ${order.customerPhone}", margin + 280f, y + 40f, bodyTextPaint)
        }
        canvas.drawText("Veículo: ${order.vehicleLabel}", margin + 12f, y + 60f, bodyTextPaint)
        canvas.drawText("Hodômetro: ${formatKm(order.mileageKm)}", margin + 12f, y + 80f, bodyTextPaint)
        canvas.drawText("Data: ${formatTimestampPtBr(order.updatedAt ?: order.createdAt)}", margin + 280f, y + 80f, bodyTextPaint)
        y += 116f

        // Telemetry & DTCs
        canvas.drawText("TELEMETRIA E CÓDIGOS DE FALHA (OBD-II)", margin, y, sectionTitlePaint)
        y += 12f
        canvas.drawRoundRect(margin, y, 595f - margin, y + 68f, 8f, 8f, borderPaint)
        canvas.drawText("BATERIA", margin + 12f, y + 18f, labelPaint)
        canvas.drawText(order.batteryVoltage.ifBlank { "Não aferido" }, margin + 12f, y + 34f, bodyTextPaint)
        canvas.drawText("LINHA COMBUSTÍVEL", margin + 180f, y + 18f, labelPaint)
        canvas.drawText(order.fuelPressure.ifBlank { "Não aferido" }, margin + 180f, y + 34f, bodyTextPaint)
        canvas.drawText("TÉCNICO RESPONSÁVEL", margin + 350f, y + 18f, labelPaint)
        canvas.drawText(order.technicianName.ifBlank { "Equipe FS" }, margin + 350f, y + 34f, bodyTextPaint)

        val dtcs = if (order.dtcCodes.isEmpty()) "Nenhum código DTC registrado" else order.dtcCodes.joinToString("  •  ")
        canvas.drawText("Códigos DTC: $dtcs", margin + 12f, y + 56f, bodyTextPaint)
        y += 88f

        // Text Blocks helper
        fun drawWrappedSection(title: String, content: String) {
            canvas.drawText(title, margin, y, sectionTitlePaint)
            y += 8f
            val text = content.ifBlank { "Sem observações registradas." }
            val layout = StaticLayout.Builder.obtain(
                text, 0, text.length, bodyTextPaint, contentWidth.toInt() - 16
            ).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1.15f).build()

            val boxHeight = (layout.height + 20f).coerceAtLeast(44f)
            canvas.drawRoundRect(margin, y, 595f - margin, y + boxHeight, 8f, 8f, borderPaint)
            canvas.save()
            canvas.translate(margin + 10f, y + 10f)
            layout.draw(canvas)
            canvas.restore()
            y += boxHeight + 18f
        }

        drawWrappedSection("QUEIXA / SINTOMA RELATADO", order.complaint)
        drawWrappedSection("ACHADOS DO DIAGNÓSTICO TÉCNICO", order.technicalFindings)
        drawWrappedSection("SERVIÇOS E RECOMENDAÇÕES", order.recommendedServices)

        // Financial / Approval Footer
        canvas.drawRoundRect(margin, y, 595f - margin, y + 66f, 8f, 8f, cardBgPaint)
        canvas.drawRoundRect(margin, y, 595f - margin, y + 66f, 8f, 8f, borderPaint)
        canvas.drawText("VALOR ESTIMADO DO ORÇAMENTO", margin + 12f, y + 22f, sectionTitlePaint)
        val pricePaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText(formatBrlCents(order.estimatedTotalCents), margin + 12f, y + 48f, pricePaint)
        canvas.drawText(
            "Aprovação do Cliente: ${order.parsedApproval.labelPt}",
            margin + 250f,
            y + 46f,
            bodyTextPaint
        )

        val footerPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
            isAntiAlias = true
        }
        canvas.drawText(
            "Documento gerado eletronicamente pelo aplicativo FS Digital • FS Diagnóstico Automotivo",
            margin,
            815f,
            footerPaint
        )
    }
}
