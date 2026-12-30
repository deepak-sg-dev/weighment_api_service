package com.suguna.weighment_api_service.service;

import com.suguna.weighment_api_service.dto.weighment.schedule.DcPdfView;
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcResponse;
import com.suguna.weighment_api_service.exception.BadRequestException;
import com.suguna.weighment_api_service.security.AuthenticatedSupervisor;
import com.suguna.weighment_api_service.service.ScheduleDcDocumentService.DcPrintBundle;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

@Service
public class DcPdfService {

    private final ScheduleDcDocumentService scheduleDcDocumentService;
    private final BreederCullsDcService breederCullsDcService;
    private final DcPdfModelMapper mapper;
    private final TemplateEngine templateEngine;
    private final HtmlToPdfRenderer pdfRenderer;

    public DcPdfService(
            ScheduleDcDocumentService scheduleDcDocumentService,
            BreederCullsDcService breederCullsDcService,
            DcPdfModelMapper mapper,
            TemplateEngine templateEngine,
            HtmlToPdfRenderer pdfRenderer) {
        this.scheduleDcDocumentService = scheduleDcDocumentService;
        this.breederCullsDcService = breederCullsDcService;
        this.mapper = mapper;
        this.templateEngine = templateEngine;
        this.pdfRenderer = pdfRenderer;
    }

    public DcPdfFile liftingPdf(AuthenticatedSupervisor session, String scheduleId) {
        DcPrintBundle bundle = scheduleDcDocumentService.getLiftingDcPrint(session, scheduleId);
        WeighmentDcResponse dc = bundle.dc();
        if (!"RETAIL".equalsIgnoreCase(dc.getSaleType())) {
            throw new BadRequestException("Retail lifting DC PDF is available for retail schedules");
        }
        return render("dc/retail-lifting-dc", mapper.toRetailLifting(bundle), documentId(dc, dc.getScheduleId()));
    }

    public DcPdfFile breederLiftingPdf(AuthenticatedSupervisor session, String scheduleId) {
        DcPrintBundle bundle = breederCullsDcService.getLiftingDcPrint(session, scheduleId);
        WeighmentDcResponse dc = bundle.dc();
        return render(
                "dc/breeder-cull-lifting-dc",
                mapper.toBreederLifting(bundle),
                documentId(dc, dc.getScheduleId()));
    }

    public DcPdfFile deliveryPdf(AuthenticatedSupervisor session, String scheduleId, String orderId) {
        DcPrintBundle bundle = scheduleDcDocumentService.getDeliveryDcPrint(session, scheduleId, orderId);
        WeighmentDcResponse dc = bundle.dc();
        return render(
                "dc/retail-delivery-dc",
                mapper.toRetailDelivery(bundle),
                documentId(dc, firstNonBlank(dc.getRefId(), dc.getDeliveryId())));
    }

    private DcPdfFile render(String template, DcPdfView view, String documentId) {
        Context context = new Context(Locale.ENGLISH);
        context.setVariable("dc", view);
        String html = templateEngine.process(template, context);
        return new DcPdfFile(pdfRenderer.render(html), "DC-" + sanitize(documentId) + ".pdf");
    }

    static String documentId(WeighmentDcResponse dc, String fallback) {
        if (dc != null && dc.getRefId() != null && !dc.getRefId().isBlank()) {
            return dc.getRefId().trim();
        }
        return fallback == null || fallback.isBlank() ? "UNKNOWN" : fallback.trim();
    }

    static String sanitize(String value) {
        String raw = value == null ? "UNKNOWN" : value.trim();
        String cleaned = raw.replaceAll("[^A-Za-z0-9._-]", "_");
        return cleaned.isBlank() ? "UNKNOWN" : cleaned;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }
}
