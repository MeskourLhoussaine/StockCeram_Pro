package com.stockceram.service.impl;

import com.stockceram.entity.Sale;
import com.stockceram.entity.SaleItem;
import com.stockceram.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import net.sf.jasperreports.engine.*;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@Slf4j
public class InvoicePdfService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Value("${stockceram.app.store.name:StockCeram Pro}")
    private String storeName;

    @Value("${stockceram.app.store.address:Maroc}")
    private String storeAddress;

    @Value("${stockceram.app.store.phone:}")
    private String storePhone;

    @Value("${stockceram.app.store.ice:}")
    private String storeIce;

    public byte[] generate(Sale sale) {
        try {
            InputStream reportStream = getClass().getResourceAsStream("/reports/invoice.jrxml");
            if (reportStream == null) {
                return generateFallbackPdf(sale);
            }

            JasperReport jasperReport = JasperCompileManager.compileReport(reportStream);

            Map<String, Object> params = buildParameters(sale);
            List<InvoiceLineBean> lines = buildLines(sale);

            JRBeanCollectionDataSource dataSource = new JRBeanCollectionDataSource(lines);
            JasperPrint jasperPrint = JasperFillManager.fillReport(jasperReport, params, dataSource);

            return JasperExportManager.exportReportToPdf(jasperPrint);

        } catch (JRException e) {
            log.error("Error generating invoice PDF for {}", sale.getInvoiceNumber(), e);
            return generateFallbackPdf(sale);
        }
    }

    private Map<String, Object> buildParameters(Sale sale) {
        Map<String, Object> params = new HashMap<>();
        params.put("STORE_NAME", storeName);
        params.put("STORE_ADDRESS", storeAddress);
        params.put("STORE_PHONE", storePhone);
        params.put("STORE_ICE", storeIce);
        params.put("INVOICE_NUMBER", sale.getInvoiceNumber());
        params.put("INVOICE_DATE", sale.getSaleDate().format(DATE_FMT));
        params.put("CASHIER_NAME", sale.getCashier().getFullName());
        params.put("CLIENT_NAME", Optional.ofNullable(sale.getClientName()).orElse("Client"));
        params.put("CLIENT_PHONE", Optional.ofNullable(sale.getClientPhone()).orElse(""));
        params.put("SUBTOTAL", sale.getSubtotal());
        params.put("DISCOUNT_PERCENT", sale.getDiscountPercent());
        params.put("DISCOUNT_AMOUNT", sale.getDiscountAmount());
        params.put("TAX_PERCENT", sale.getTaxPercent());
        params.put("TAX_AMOUNT", sale.getTaxAmount());
        params.put("TOTAL_AMOUNT", sale.getTotalAmount());
        params.put("AMOUNT_PAID", sale.getAmountPaid());
        params.put("CHANGE_AMOUNT", sale.getChangeAmount());
        params.put("PAYMENT_METHOD", sale.getPaymentMethod().getLabel());
        params.put("STATUS", sale.getStatus().name());
        params.put("NOTES", Optional.ofNullable(sale.getNotes()).orElse(""));

        InputStream logoStream = getClass().getResourceAsStream("/static/images/logo.png");
        if (logoStream != null) {
            params.put("LOGO", logoStream);
        }

        return params;
    }

    private List<InvoiceLineBean> buildLines(Sale sale) {
        List<InvoiceLineBean> lines = new ArrayList<>();
        int lineNum = 1;
        for (SaleItem item : sale.getItems()) {
            InvoiceLineBean bean = new InvoiceLineBean();
            bean.setLineNumber(lineNum++);
            bean.setReference(item.getProductReference());
            bean.setDescription(item.getProductName());
            bean.setQuantity(item.getQuantity().toPlainString());
            bean.setUnit(item.getUnitType().getLabel());
            bean.setUnitPrice(item.getUnitPrice());
            bean.setDiscount(item.getDiscountPercent());
            bean.setTotal(item.getLineTotal());
            lines.add(bean);
        }
        return lines;
    }

    /**
     * Fallback: generate a simple plain-text styled PDF using iText
     * when the JRXML template is not found.
     */
    private byte[] generateFallbackPdf(Sale sale) {
        try {
            com.itextpdf.text.Document document = new com.itextpdf.text.Document(
                    com.itextpdf.text.PageSize.A4, 40, 40, 60, 60
            );
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            com.itextpdf.text.pdf.PdfWriter.getInstance(document, baos);
            document.open();

            com.itextpdf.text.Font titleFont = new com.itextpdf.text.Font(
                    com.itextpdf.text.Font.FontFamily.HELVETICA, 18,
                    com.itextpdf.text.Font.BOLD, com.itextpdf.text.BaseColor.DARK_GRAY
            );
            com.itextpdf.text.Font headerFont = new com.itextpdf.text.Font(
                    com.itextpdf.text.Font.FontFamily.HELVETICA, 11,
                    com.itextpdf.text.Font.BOLD
            );
            com.itextpdf.text.Font normalFont = new com.itextpdf.text.Font(
                    com.itextpdf.text.Font.FontFamily.HELVETICA, 10
            );
            com.itextpdf.text.Font smallFont = new com.itextpdf.text.Font(
                    com.itextpdf.text.Font.FontFamily.HELVETICA, 9
            );

            // Header
            com.itextpdf.text.Paragraph title = new com.itextpdf.text.Paragraph(storeName, titleFont);
            title.setAlignment(com.itextpdf.text.Element.ALIGN_CENTER);
            document.add(title);
            document.add(new com.itextpdf.text.Paragraph(storeAddress, normalFont));
            document.add(new com.itextpdf.text.Paragraph("Tél: " + storePhone, normalFont));
            document.add(com.itextpdf.text.Chunk.NEWLINE);

            // Invoice details
            com.itextpdf.text.Paragraph invoiceTitle = new com.itextpdf.text.Paragraph(
                    "FACTURE N° " + sale.getInvoiceNumber(), headerFont
            );
            invoiceTitle.setAlignment(com.itextpdf.text.Element.ALIGN_CENTER);
            document.add(invoiceTitle);
            document.add(new com.itextpdf.text.Paragraph(
                    "Date: " + sale.getSaleDate().format(DATE_FMT), normalFont
            ));
            document.add(new com.itextpdf.text.Paragraph(
                    "Caissier: " + sale.getCashier().getFullName(), normalFont
            ));
            if (sale.getClientName() != null) {
                document.add(new com.itextpdf.text.Paragraph("Client: " + sale.getClientName(), normalFont));
            }
            document.add(com.itextpdf.text.Chunk.NEWLINE);

            // Items table
            float[] colWidths = {0.5f, 2f, 3f, 1f, 1f, 1.5f, 1.5f};
            com.itextpdf.text.pdf.PdfPTable table = new com.itextpdf.text.pdf.PdfPTable(colWidths);
            table.setWidthPercentage(100);

            addTableHeader(table, "#", headerFont);
            addTableHeader(table, "Réf.", headerFont);
            addTableHeader(table, "Désignation", headerFont);
            addTableHeader(table, "Qté", headerFont);
            addTableHeader(table, "Unité", headerFont);
            addTableHeader(table, "P.U (MAD)", headerFont);
            addTableHeader(table, "Total (MAD)", headerFont);

            int i = 1;
            for (SaleItem item : sale.getItems()) {
                addTableCell(table, String.valueOf(i++), normalFont, com.itextpdf.text.Element.ALIGN_CENTER);
                addTableCell(table, item.getProductReference(), normalFont, com.itextpdf.text.Element.ALIGN_LEFT);
                addTableCell(table, item.getProductName(), normalFont, com.itextpdf.text.Element.ALIGN_LEFT);
                addTableCell(table, item.getQuantity().toPlainString(), normalFont, com.itextpdf.text.Element.ALIGN_RIGHT);
                addTableCell(table, item.getUnitType().getLabel(), normalFont, com.itextpdf.text.Element.ALIGN_CENTER);
                addTableCell(table, String.format("%.2f", item.getUnitPrice()), normalFont, com.itextpdf.text.Element.ALIGN_RIGHT);
                addTableCell(table, String.format("%.2f", item.getLineTotal()), normalFont, com.itextpdf.text.Element.ALIGN_RIGHT);
            }

            document.add(table);
            document.add(com.itextpdf.text.Chunk.NEWLINE);

            // Totals
            String totals = String.format(
                    "Sous-total HT: %.2f MAD\nRemise (%.0f%%): -%.2f MAD\nTVA (%.0f%%): +%.2f MAD\n",
                    sale.getSubtotal(), sale.getDiscountPercent(), sale.getDiscountAmount(),
                    sale.getTaxPercent(), sale.getTaxAmount()
            );
            document.add(new com.itextpdf.text.Paragraph(totals, normalFont));

            com.itextpdf.text.Font totalBold = new com.itextpdf.text.Font(
                    com.itextpdf.text.Font.FontFamily.HELVETICA, 13,
                    com.itextpdf.text.Font.BOLD
            );
            com.itextpdf.text.Paragraph totalPara = new com.itextpdf.text.Paragraph(
                    String.format("TOTAL TTC: %.2f MAD", sale.getTotalAmount()), totalBold
            );
            totalPara.setAlignment(com.itextpdf.text.Element.ALIGN_RIGHT);
            document.add(totalPara);
            document.add(new com.itextpdf.text.Paragraph(
                    String.format("Paiement: %s | Montant reçu: %.2f MAD | Rendu: %.2f MAD",
                            sale.getPaymentMethod().getLabel(),
                            sale.getAmountPaid(), sale.getChangeAmount()),
                    normalFont
            ));

            document.add(com.itextpdf.text.Chunk.NEWLINE);
            com.itextpdf.text.Paragraph footer = new com.itextpdf.text.Paragraph(
                    "Merci pour votre confiance !", smallFont
            );
            footer.setAlignment(com.itextpdf.text.Element.ALIGN_CENTER);
            document.add(footer);

            document.close();
            return baos.toByteArray();

        } catch (Exception ex) {
            log.error("Error generating fallback PDF", ex);
            throw new BusinessException("Erreur lors de la génération de la facture", "PDF_ERROR");
        }
    }

    private void addTableHeader(com.itextpdf.text.pdf.PdfPTable table, String text,
                                 com.itextpdf.text.Font font) {
        com.itextpdf.text.pdf.PdfPCell cell = new com.itextpdf.text.pdf.PdfPCell(
                new com.itextpdf.text.Phrase(text, font)
        );
        cell.setBackgroundColor(new com.itextpdf.text.BaseColor(220, 220, 220));
        cell.setPadding(5);
        table.addCell(cell);
    }

    private void addTableCell(com.itextpdf.text.pdf.PdfPTable table, String text,
                               com.itextpdf.text.Font font, int alignment) {
        com.itextpdf.text.pdf.PdfPCell cell = new com.itextpdf.text.pdf.PdfPCell(
                new com.itextpdf.text.Phrase(text, font)
        );
        cell.setHorizontalAlignment(alignment);
        cell.setPadding(4);
        table.addCell(cell);
    }

    // Bean for JasperReports DataSource
    public static class InvoiceLineBean {
        private int lineNumber;
        private String reference;
        private String description;
        private String quantity;
        private String unit;
        private BigDecimal unitPrice;
        private BigDecimal discount;
        private BigDecimal total;

        public int getLineNumber() { return lineNumber; }
        public void setLineNumber(int lineNumber) { this.lineNumber = lineNumber; }
        public String getReference() { return reference; }
        public void setReference(String reference) { this.reference = reference; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getQuantity() { return quantity; }
        public void setQuantity(String quantity) { this.quantity = quantity; }
        public String getUnit() { return unit; }
        public void setUnit(String unit) { this.unit = unit; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
        public BigDecimal getDiscount() { return discount; }
        public void setDiscount(BigDecimal discount) { this.discount = discount; }
        public BigDecimal getTotal() { return total; }
        public void setTotal(BigDecimal total) { this.total = total; }
    }
}
