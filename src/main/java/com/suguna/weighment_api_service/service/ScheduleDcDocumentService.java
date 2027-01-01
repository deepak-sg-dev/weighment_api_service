package com.suguna.weighment_api_service.service;

import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.domain.LiftingSchedule;
import com.suguna.weighment_api_service.dto.weighment.schedule.PartyContactDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleBranchDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleCustomerDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleDcDocumentDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleDeliveryDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleSupervisorDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.ScheduleVehicleDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcLineDto;
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcResponse;
import com.suguna.weighment_api_service.dto.weighment.schedule.WeighmentDcTotalsDto;
import com.suguna.weighment_api_service.exception.BadRequestException;
import com.suguna.weighment_api_service.exception.ResourceNotFoundException;
import com.suguna.weighment_api_service.integration.oracle.ScheduleDcAddressSqlClient;
import com.suguna.weighment_api_service.integration.oracle.ScheduleDcAddressSqlClient.PartyAddress;
import com.suguna.weighment_api_service.integration.oracle.TransactionSqlClient;
import com.suguna.weighment_api_service.integration.oracle.TransactionSqlClient.SubmissionHeaderSnapshot;
import com.suguna.weighment_api_service.integration.oracle.WeighmentDetailSqlClient;
import com.suguna.weighment_api_service.integration.oracle.WeighmentDetailSqlClient.StoredWeighmentDetailLine;
import com.suguna.weighment_api_service.mapper.ScheduleMapper;
import com.suguna.weighment_api_service.repository.ItemGstRepository;
import com.suguna.weighment_api_service.security.AuthenticatedSupervisor;
import com.suguna.weighment_api_service.util.BirdTypeNormalizer;
import com.suguna.weighment_api_service.util.DcItemCodeSupport;
import com.suguna.weighment_api_service.util.RegisteredOfficeAddressSupport;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import com.suguna.weighment_api_service.util.WeighmentSubmitKeys;
import com.suguna.weighment_api_service.integration.oracle.ItemGstSqlClient.ItemGstInfo;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Service;

@Service
public class ScheduleDcDocumentService {

    private static final Executor DC_IO = Executors.newFixedThreadPool(6, runnable -> {
        Thread thread = new Thread(runnable, "dc-oracle");
        thread.setDaemon(true);
        return thread;
    });

    private final ScheduleAccessService scheduleAccessService;
    private final ScheduleRetailEnrichmentService retailEnrichmentService;
    private final ScheduleDcAddressSqlClient scheduleDcAddressSqlClient;
    private final ItemGstRepository itemGstRepository;
    private final OracleErpProperties erpProperties;
    private final TransactionSqlClient transactionSqlClient;
    private final WeighmentDetailSqlClient weighmentDetailSqlClient;

    public ScheduleDcDocumentService(
            ScheduleAccessService scheduleAccessService,
            ScheduleRetailEnrichmentService retailEnrichmentService,
            ScheduleDcAddressSqlClient scheduleDcAddressSqlClient,
            ItemGstRepository itemGstRepository,
            OracleErpProperties erpProperties,
            TransactionSqlClient transactionSqlClient,
            WeighmentDetailSqlClient weighmentDetailSqlClient) {
        this.scheduleAccessService = scheduleAccessService;
        this.retailEnrichmentService = retailEnrichmentService;
        this.scheduleDcAddressSqlClient = scheduleDcAddressSqlClient;
        this.itemGstRepository = itemGstRepository;
        this.erpProperties = erpProperties;
        this.transactionSqlClient = transactionSqlClient;
        this.weighmentDetailSqlClient = weighmentDetailSqlClient;
    }

    public WeighmentDcResponse getLiftingDc(AuthenticatedSupervisor session, String scheduleId) {
        return getLiftingDc(session, scheduleAccessService.requireLiftingForDc(session, scheduleId));
    }

    /** Same lifting DC as {@link #getLiftingDc(AuthenticatedSupervisor, String)} when the schedule is already loaded. */
    public WeighmentDcResponse getLiftingDc(AuthenticatedSupervisor session, LiftingSchedule schedule) {
        return getLiftingDc(
                session, schedule, retailEnrichmentService.resolveSaleType(schedule.getOrderSource()), null);
    }

    /**
     * Lifting DC for an already loaded schedule. {@code saleType} and {@code birdType} override the
     * default retail/wholesale mapping when the caller already resolved them (for example BRCULLS).
     */
    public WeighmentDcResponse getLiftingDc(
            AuthenticatedSupervisor session, LiftingSchedule schedule, String saleType, String birdType) {
        String resolvedSaleType = saleType == null || saleType.isBlank()
                ? retailEnrichmentService.resolveSaleType(schedule.getOrderSource())
                : saleType.trim();
        String supervisorCode = liftingSupervisorCode(session, schedule);
        CompletableFuture<Optional<SubmissionHeaderSnapshot>> headerF = CompletableFuture.supplyAsync(
                () -> transactionSqlClient.findSubmissionHeader(schedule.getScheduleId(), supervisorCode), DC_IO);
        CompletableFuture<List<StoredWeighmentDetailLine>> linesF = CompletableFuture.supplyAsync(
                () -> weighmentDetailSqlClient.listLiftingCompleteLines(
                        WeighmentSubmitKeys.transactionKey(schedule.getScheduleId())),
                DC_IO);
        CompletableFuture<DcLookups> lookupsF = loadPrintLookups(schedule);
        return loadLiftingDc(
                        session, schedule, resolvedSaleType, birdType, headerF, linesF, lookupsF)
                .dc();
    }

    /** Same lifting DC payload plus print-only header fields used by the PDF slip. */
    public DcPrintBundle getLiftingDcPrint(AuthenticatedSupervisor session, String scheduleId) {
        LiftingSchedule schedule = scheduleAccessService.requireLiftingForDc(session, scheduleId);
        return getLiftingDcPrint(
                session, schedule, retailEnrichmentService.resolveSaleType(schedule.getOrderSource()), null);
    }

    /** Public PDF: load the lifting schedule by id with no supervisor token. */
    public DcPrintBundle getLiftingDcPrintPublic(String scheduleId) {
        LiftingSchedule schedule = scheduleAccessService.requireLiftingForPublicDc(scheduleId);
        return getLiftingDcPrint(
                null, schedule, retailEnrichmentService.resolveSaleType(schedule.getOrderSource()), null);
    }

    /** Lifting DC print bundle for an already loaded schedule, including breeder culls. */
    public DcPrintBundle getLiftingDcPrint(
            AuthenticatedSupervisor session, LiftingSchedule schedule, String saleType, String birdType) {
        String resolvedSaleType = saleType == null || saleType.isBlank()
                ? retailEnrichmentService.resolveSaleType(schedule.getOrderSource())
                : saleType.trim();
        String supervisorCode = liftingSupervisorCode(session, schedule);
        CompletableFuture<Optional<SubmissionHeaderSnapshot>> headerF = CompletableFuture.supplyAsync(
                () -> transactionSqlClient.findSubmissionHeader(schedule.getScheduleId(), supervisorCode), DC_IO);
        CompletableFuture<List<StoredWeighmentDetailLine>> linesF = CompletableFuture.supplyAsync(
                () -> weighmentDetailSqlClient.listLiftingCompleteLines(
                        WeighmentSubmitKeys.transactionKey(schedule.getScheduleId())),
                DC_IO);
        DcPrintBundle bundle =
                loadLiftingDc(session, schedule, resolvedSaleType, birdType, headerF, linesF, loadPrintLookups(schedule));
        return new DcPrintBundle(bundle.dc(), bundle.extras(), blankToNull(schedule.getTraderMobile()));
    }

    private DcPrintBundle loadLiftingDc(
            AuthenticatedSupervisor session,
            LiftingSchedule schedule,
            String saleType,
            String birdType,
            CompletableFuture<Optional<SubmissionHeaderSnapshot>> headerF,
            CompletableFuture<List<StoredWeighmentDetailLine>> linesF,
            CompletableFuture<DcLookups> lookupsF) {
        SubmissionHeaderSnapshot header = join(headerF).orElse(null);
        WeighmentDcResponse dc = buildDc(
                session,
                schedule,
                saleType,
                WeighmentDcResponse.TYPE_LIFTING,
                null,
                null,
                header,
                join(linesF),
                join(lookupsF),
                birdType);
        return new DcPrintBundle(dc, DcPrintExtras.from(header));
    }

    public WeighmentDcResponse getDeliveryDc(
            AuthenticatedSupervisor session, String scheduleId, String orderId) {
        return getDeliveryDcPrint(session, scheduleId, orderId).dc();
    }

    /** Same delivery DC payload plus print-only header fields used by the PDF slip. */
    public DcPrintBundle getDeliveryDcPrint(
            AuthenticatedSupervisor session, String scheduleId, String orderId) {
        if (orderId == null || orderId.isBlank()) {
            throw new BadRequestException("orderId is required");
        }
        LiftingSchedule schedule = session == null
                ? scheduleAccessService.requireLiftingForPublicDc(scheduleId)
                : scheduleAccessService.requireLiftingForDc(session, scheduleId);
        return buildDeliveryDcPrint(session, schedule, orderId);
    }

    /** Public PDF: load the delivery schedule by id with no supervisor token. */
    public DcPrintBundle getDeliveryDcPrintPublic(String scheduleId, String orderId) {
        return getDeliveryDcPrint(null, scheduleId, orderId);
    }

    private DcPrintBundle buildDeliveryDcPrint(
            AuthenticatedSupervisor session, LiftingSchedule schedule, String orderId) {
        String saleType = retailEnrichmentService.resolveSaleType(schedule.getOrderSource());
        if (!"RETAIL".equals(saleType)) {
            throw new BadRequestException("Delivery DC is only available for retail schedules");
        }
        String liftingSupervisor = liftingSupervisorCode(session, schedule);
        CompletableFuture<ScheduleDeliveryDto> shopF = CompletableFuture.supplyAsync(
                () -> retailEnrichmentService.loadOneDelivery(liftingSupervisor, schedule, orderId), DC_IO);
        CompletableFuture<DcLookups> lookupsF = loadPrintLookups(schedule);
        ScheduleDeliveryDto shop = join(shopF);
        if (shop == null) {
            throw new ResourceNotFoundException(
                    "Delivery order not found: " + orderId.trim() + " on schedule "
                            + ScheduleIdSupport.normalize(schedule.getScheduleId()));
        }
        CompletableFuture<Optional<SubmissionHeaderSnapshot>> headerF = CompletableFuture.supplyAsync(
                () -> transactionSqlClient.findDeliverySubmissionHeader(
                        schedule.getScheduleId(), shop.getDeliveryId()),
                DC_IO);
        CompletableFuture<List<StoredWeighmentDetailLine>> linesF = CompletableFuture.supplyAsync(
                () -> weighmentDetailSqlClient.listDeliveryCompleteLines(
                        WeighmentSubmitKeys.deliveryTransactionKey(
                                schedule.getScheduleId(), shop.getDeliveryId())),
                DC_IO);
        SubmissionHeaderSnapshot header = join(headerF).orElse(null);
        WeighmentDcResponse dc = buildDc(
                session,
                schedule,
                saleType,
                WeighmentDcResponse.TYPE_DELIVERY,
                shop,
                shop.getDeliveryId(),
                header,
                join(linesF),
                join(lookupsF),
                null);
        return new DcPrintBundle(dc, DcPrintExtras.from(header), blankToNull(schedule.getTraderMobile()));
    }

    private CompletableFuture<DcLookups> loadPrintLookups(LiftingSchedule schedule) {
        String itemCode = DcItemCodeSupport.resolveSegment1(schedule, erpProperties);
        Long organizationId = DcItemCodeSupport.parseOrganizationId(schedule.getBranchId());
        String breed = firstNonBlank(schedule.getProductName(), schedule.getOperationType());
        CompletableFuture<Optional<PartyAddress>> branchF = CompletableFuture.supplyAsync(
                () -> scheduleDcAddressSqlClient.findBranchAddress(
                        schedule.getBranchId(), schedule.getBranchCode()),
                DC_IO);
        CompletableFuture<Optional<String>> officeF = CompletableFuture.supplyAsync(
                () -> scheduleDcAddressSqlClient.findRegisteredOffice(
                        schedule.getBranchId(), schedule.getBranchCode()),
                DC_IO);
        CompletableFuture<Optional<ItemGstInfo>> gstF = CompletableFuture.supplyAsync(
                () -> itemGstRepository.find(itemCode, organizationId, schedule.getBranchCode(), breed),
                DC_IO);
        return CompletableFuture.allOf(branchF, officeF, gstF)
                .thenApply(ignored -> new DcLookups(join(branchF), join(officeF), join(gstF)));
    }

    private WeighmentDcResponse buildDc(
            AuthenticatedSupervisor session,
            LiftingSchedule schedule,
            String saleType,
            String documentType,
            ScheduleDeliveryDto shop,
            String deliveryId,
            SubmissionHeaderSnapshot header,
            List<StoredWeighmentDetailLine> stored,
            DcLookups lookups,
            String birdTypeOverride) {
        ScheduleBranchDto branch = ScheduleMapper.toBranch(
                schedule, session == null ? null : session.getSupervisor());
        ScheduleCustomerDto customer = ScheduleMapper.toCustomer(schedule);
        lookups.branchAddress.ifPresent(address -> ScheduleMapper.applyBranchAddress(branch, address));
        if (customer.getAddress() == null) {
            customer.setAddress(customer.getLocation());
        }

        ScheduleDcDocumentDto print = ScheduleMapper.toDcDocument(schedule);
        lookups.gst.ifPresent(info -> {
            if (info.hsnCode() != null) {
                print.setHsnCode(info.hsnCode());
            }
            if (info.taxCode() != null) {
                print.setTaxCode(info.taxCode());
            }
        });
        lookups.registeredOffice
                .map(RegisteredOfficeAddressSupport::parse)
                .ifPresent(office -> ScheduleMapper.applyRegisteredOffice(print, office));
        String regionCode = lookups.branchAddress.map(PartyAddress::regionCode).orElse(null);
        if (regionCode != null && !regionCode.isBlank()) {
            ScheduleMapper.applyDcRegionCompany(print, regionCode, print.getCompany());
        }
        if (customer.getGstNo() != null) {
            print.setTraderGstNo(customer.getGstNo());
        }
        String refId = header == null ? null : blankToNull(header.refId());
        if (refId != null) {
            print.setSlipNo(refId);
        }
        if (print.getPlaceOfSupply() == null) {
            print.setPlaceOfSupply(firstNonBlank(customer.getState(), branch.getState()));
        }

        List<WeighmentDcLineDto> lines = mapLines(stored, true);
        WeighmentDcTotalsDto totals = totalsFrom(header, lines);

        WeighmentDcResponse.WeighmentDcResponseBuilder builder = WeighmentDcResponse.builder()
                .success(true)
                .documentType(documentType)
                .scheduleId(ScheduleIdSupport.normalize(schedule.getScheduleId()))
                .refId(refId)
                .scheduledAt(ScheduleMapper.formatScheduledAt(schedule.getScheduledAt()))
                .saleType(saleType)
                .birdType(headerBirdType(header, schedule, birdTypeOverride))
                .scaleType(schedule.getScaleType())
                .branch(branch)
                .customer(customer)
                .supervisor(toSupervisor(session, schedule))
                .vehicle(toVehicle(schedule, header))
                .print(print)
                .lines(lines)
                .totals(totals)
                .weighmentStartedAt(formatTs(header == null ? null : header.wmStartTime()))
                .weighmentCompletedAt(formatTs(header == null ? null : header.wmEndTime()))
                .scaleNo(header == null ? null : blankToNull(header.scaleNo()))
                .birdStockNos(header == null ? null : header.birdStockNos())
                .feedStock(header == null ? null : header.feedStockBags());

        if (WeighmentDcResponse.TYPE_LIFTING.equals(documentType)) {
            PartyContactDto farmer = new PartyContactDto();
            farmer.setId(firstNonBlank(schedule.getFarmerId(), schedule.getBranchCode()));
            farmer.setName(schedule.getFarmerName());
            farmer.setMobile(schedule.getFarmerMobile());
            builder.farmer(farmer);
            builder.farm(ScheduleMapper.toFarmSummary(schedule));
            builder.plannedQuantityKg(schedule.getPlannedQuantityKg());
        } else {
            builder.deliveryId(deliveryId);
            builder.deliveryCustomer(toDeliveryCustomer(shop));
            builder.orderedQuantityKg(
                    header != null && header.orderedQty() != null ? header.orderedQty() : shop.getQuantityKg());
        }
        return builder.build();
    }

    private static ScheduleCustomerDto toDeliveryCustomer(ScheduleDeliveryDto shop) {
        if (shop == null) {
            return null;
        }
        return ScheduleCustomerDto.builder()
                .code(blankToNull(shop.getCustomerCode()))
                .name(firstNonBlank(shop.getCustomerName(), shop.getDropPointName()))
                .location(blankToNull(shop.getLocation()))
                .address(blankToNull(shop.getLocation()))
                .gstNo(blankToNull(shop.getGstNo()))
                .build();
    }

    private static ScheduleSupervisorDto toSupervisor(AuthenticatedSupervisor session, LiftingSchedule schedule) {
        ScheduleSupervisorDto dto = new ScheduleSupervisorDto();
        String liftingCode = blankToNull(schedule.getSupervisorId());
        String sessionCode = session == null || session.getSupervisor() == null
                ? null
                : session.getSupervisor().getCode();
        dto.setCode(liftingCode != null ? liftingCode : sessionCode);
        if (session != null
                && session.getSupervisor() != null
                && (liftingCode == null || liftingCode.equalsIgnoreCase(sessionCode))) {
            dto.setName(session.getSupervisor().getName());
        }
        return dto;
    }

    private static ScheduleVehicleDto toVehicle(LiftingSchedule schedule, SubmissionHeaderSnapshot header) {
        ScheduleVehicleDto vehicle = new ScheduleVehicleDto();
        String number = header == null ? null : blankToNull(header.vehicleNo());
        vehicle.setNumber(number != null ? number : schedule.getVehicleNumber());
        vehicle.setDriverName(schedule.getDriverName());
        vehicle.setDriverMobile(schedule.getDriverMobile());
        return vehicle;
    }

    private static List<WeighmentDcLineDto> mapLines(List<StoredWeighmentDetailLine> stored, boolean includeCategory) {
        List<WeighmentDcLineDto> lines = new ArrayList<>();
        if (stored == null) {
            return lines;
        }
        int fallbackSeq = 1;
        for (StoredWeighmentDetailLine row : stored) {
            int seq = row.lineSequence() != null ? row.lineSequence() : fallbackSeq;
            WeighmentDcLineDto.WeighmentDcLineDtoBuilder line = WeighmentDcLineDto.builder()
                    .sequence(seq)
                    .birdsApplied(row.birdsApplied())
                    .net(row.netWt())
                    .averageBirdWeight(row.avgBirdWt())
                    .weightDifference(row.weightDifference());
            if (includeCategory) {
                line.category(displayCategory(row.category()));
            }
            lines.add(line.build());
            fallbackSeq++;
        }
        return lines;
    }

    private static WeighmentDcTotalsDto totalsFrom(
            SubmissionHeaderSnapshot header, List<WeighmentDcLineDto> lines) {
        int birds = 0;
        double net = 0D;
        boolean anyNet = false;
        for (WeighmentDcLineDto line : lines) {
            if (line.getBirdsApplied() != null) {
                birds += line.getBirdsApplied();
            }
            if (line.getNet() != null) {
                net += line.getNet();
                anyNet = true;
            }
        }
        Integer totalBirds = header != null && header.noOfBirds() != null ? header.noOfBirds() : birds;
        Double netWeight = header != null && header.netWt() != null ? header.netWt() : (anyNet ? net : null);
        Double avg = header != null ? header.avgWt() : null;
        if (avg == null && totalBirds != null && totalBirds > 0 && netWeight != null) {
            avg = netWeight / totalBirds;
        }
        return WeighmentDcTotalsDto.builder()
                .totalBirds(totalBirds)
                .netWeightKg(netWeight)
                .averageBirdWeightKg(avg)
                .build();
    }

    private static String headerBirdType(
            SubmissionHeaderSnapshot header, LiftingSchedule schedule, String birdTypeOverride) {
        if (header != null && header.birdType() != null && !header.birdType().isBlank()) {
            return header.birdType().trim();
        }
        if (birdTypeOverride != null && !birdTypeOverride.isBlank()) {
            return birdTypeOverride.trim();
        }
        return BirdTypeNormalizer.fromOrderType(schedule.getOperationType());
    }

    private static String liftingSupervisorCode(AuthenticatedSupervisor session, LiftingSchedule schedule) {
        if (schedule.getSupervisorId() != null && !schedule.getSupervisorId().isBlank()) {
            return schedule.getSupervisorId().trim();
        }
        if (session == null || session.getSupervisor() == null) {
            return null;
        }
        return session.getSupervisor().getCode();
    }

    private static String displayCategory(String category) {
        if (category == null || category.isBlank()) {
            return "Normal";
        }
        String raw = category.trim();
        return raw.substring(0, 1).toUpperCase(Locale.ROOT)
                + raw.substring(1).toLowerCase(Locale.ROOT);
    }

    private static String formatTs(Timestamp timestamp) {
        return timestamp == null ? null : ScheduleMapper.formatOptionalInstant(timestamp.toInstant());
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static <T> T join(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw ex;
        }
    }

    private record DcLookups(
            Optional<PartyAddress> branchAddress,
            Optional<String> registeredOffice,
            Optional<ItemGstInfo> gst) {}

    public record DcPrintBundle(WeighmentDcResponse dc, DcPrintExtras extras, String traderMobile) {
        public DcPrintBundle(WeighmentDcResponse dc, DcPrintExtras extras) {
            this(dc, extras, null);
        }
    }

    public record DcPrintExtras(
            String remarks, Integer errorCount, Integer abortCount, Timestamp vehicleIn, Timestamp vehicleOut) {

        static DcPrintExtras from(SubmissionHeaderSnapshot header) {
            if (header == null) {
                return new DcPrintExtras(null, null, null, null, null);
            }
            return new DcPrintExtras(
                    header.remarks(),
                    header.errorCount(),
                    header.abortCount(),
                    header.wmStartTime(),
                    header.vehicleOuttime());
        }
    }
}
