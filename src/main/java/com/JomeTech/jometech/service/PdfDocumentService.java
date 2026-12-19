package com.JomeTech.jometech.service;

import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.BuildOrder;
import com.JomeTech.jometech.model.OrderAddon;
import com.JomeTech.jometech.model.OrderPaymentMilestone;
import com.JomeTech.jometech.repository.BuildOrderRepository;
import com.JomeTech.jometech.repository.OrderPaymentMilestoneRepository;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PdfDocumentService {

    private final BuildOrderRepository buildOrderRepository;
    private final OrderPaymentMilestoneRepository milestoneRepository;

    @Value("${app.company-name:JOME-TECH ENGINEERING LIMITED}")
    private String companyName;

    @Transactional(readOnly = true)
    @Auditable(action = "DOWNLOAD_PROFORMA_PDF")
    public byte[] generateOrderProformaPdf(UUID buildOrderId, AppUser currentUser) {
        BuildOrder order = buildOrderRepository.findById(buildOrderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
        if (currentUser.getRoles().contains("CLIENT") && !order.getClient().getId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You are not authorized to download this proforma invoice");
        }

        List<OrderPaymentMilestone> milestones = milestoneRepository.findByBuildOrderIdOrderByCreatedAtAsc(buildOrderId);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = new Font(Font.HELVETICA, 18, Font.BOLD);
            Font subTitleFont = new Font(Font.HELVETICA, 12, Font.BOLD);
            Font bodyFont = new Font(Font.HELVETICA, 10, Font.NORMAL);

            document.add(new Paragraph(companyName.toUpperCase(), titleFont));
            document.add(new Paragraph("Proforma Invoice / Quote: " + order.getOrderNumber(), subTitleFont));
            document.add(new Paragraph(" ", bodyFont));

            document.add(new Paragraph("Client Name: " + order.getClient().getFullName(), bodyFont));
            document.add(new Paragraph("Phone: " + order.getClient().getPhoneNumber() + " | ID: " + order.getClient().getNationalId(), bodyFont));
            document.add(new Paragraph("Vehicle Reg / Chassis: " +
                    (order.getRegistrationNumber() != null ? order.getRegistrationNumber() : order.getChassisNumber()), bodyFont));
            document.add(new Paragraph("Body Color: " + order.getBodyColor() +
                    (order.getCabinColor() != null ? " | Cabin Color: " + order.getCabinColor() : ""), bodyFont));

            String quotedText = (order.getTotalQuotedAmount() != null)
                    ? "KES " + order.getTotalQuotedAmount()
                    : "Pending Quote";
            document.add(new Paragraph("Total Quoted Amount: " + quotedText, subTitleFont));
            document.add(new Paragraph(" ", bodyFont));

            if (order.getAddons() != null && !order.getAddons().isEmpty()) {
                document.add(new Paragraph("Selected Add-Ons & Accessories", subTitleFont));
                document.add(new Paragraph(" ", bodyFont));

                PdfPTable addonTable = new PdfPTable(4);
                addonTable.setWidthPercentage(100);
                addonTable.addCell("Add-On");
                addonTable.addCell("Qty");
                addonTable.addCell("Unit Price (KES)");
                addonTable.addCell("Subtotal (KES)");

                for (OrderAddon addon : order.getAddons()) {
                    BigDecimal subtotal = addon.getLockedUnitPrice().multiply(BigDecimal.valueOf(addon.getQuantity()));
                    addonTable.addCell(addon.getAddonOption().getName());
                    addonTable.addCell(String.valueOf(addon.getQuantity()));
                    addonTable.addCell(addon.getLockedUnitPrice().toString());
                    addonTable.addCell(subtotal.toString());
                }
                document.add(addonTable);
                document.add(new Paragraph(" ", bodyFont));
            }


            document.add(new Paragraph("Payment Schedule", subTitleFont));
            document.add(new Paragraph(" ", bodyFont));

            PdfPTable table = new PdfPTable(4);
            table.setWidthPercentage(100);
            table.addCell("Milestone");
            table.addCell("Percentage");
            table.addCell("Amount Due (KES)");
            table.addCell("Status");

            for (OrderPaymentMilestone m : milestones) {
                table.addCell(m.getMilestoneName());
                table.addCell(m.getPercentage() + "%");
                table.addCell(m.getAmountDue().toString());
                table.addCell(m.getPaymentStatus().name());
            }

            document.add(table);
            document.close();
            return out.toByteArray();
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "PDF_GENERATION_FAILED", "Failed to generate proforma PDF");
        }
    }
}