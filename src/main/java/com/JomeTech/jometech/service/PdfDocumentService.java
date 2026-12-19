package com.JomeTech.jometech.service;

import com.JomeTech.jometech.model.BuildOrder;
import com.JomeTech.jometech.model.OrderPaymentMilestone;
import com.JomeTech.jometech.repository.BuildOrderRepository;
import com.JomeTech.jometech.repository.OrderPaymentMilestoneRepository;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PdfDocumentService {

    private final BuildOrderRepository buildOrderRepository;
    private final OrderPaymentMilestoneRepository milestoneRepository;

    @Transactional(readOnly = true)
    public byte[] generateOrderProformaPdf(UUID buildOrderId) {
        BuildOrder order = buildOrderRepository.findById(buildOrderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));

        List<OrderPaymentMilestone> milestones = milestoneRepository.findByBuildOrderIdOrderByCreatedAtAsc(buildOrderId);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = new Font(Font.HELVETICA, 18, Font.BOLD);
            Font subTitleFont = new Font(Font.HELVETICA, 12, Font.BOLD);
            Font bodyFont = new Font(Font.HELVETICA, 10, Font.NORMAL);

            document.add(new Paragraph("JOME-TECH ENGINEERING LIMITED", titleFont));
            document.add(new Paragraph("Proforma Invoice / Quote: " + order.getOrderNumber(), subTitleFont));
            document.add(new Paragraph(" ", bodyFont));

            document.add(new Paragraph("Client Name: " + order.getClient().getFullName(), bodyFont));
            document.add(new Paragraph("Phone: " + order.getClient().getPhoneNumber() + " | ID: " + order.getClient().getNationalId(), bodyFont));
            document.add(new Paragraph("Vehicle Reg / Chassis: " +
                    (order.getRegistrationNumber() != null ? order.getRegistrationNumber() : order.getChassisNumber()), bodyFont));
            document.add(new Paragraph("Body Color: " + order.getBodyColor() +
                    (order.getCabinColor() != null ? " | Cabin Color: " + order.getCabinColor() : ""), bodyFont));
            document.add(new Paragraph("Total Quoted Amount: KES " + order.getTotalQuotedAmount(), subTitleFont));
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
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "PDF_GENERATION_FAILED", "Failed to generate proforma PDF");
        }
    }
}
