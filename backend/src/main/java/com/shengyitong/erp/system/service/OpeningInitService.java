package com.shengyitong.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.audit.AuditLogService;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.common.idempotency.IdempotencyService;
import com.shengyitong.erp.finance.service.FinanceOpeningLedgerService;
import com.shengyitong.erp.inventory.service.StockLedgerService;
import com.shengyitong.erp.master.entity.MstAccount;
import com.shengyitong.erp.master.entity.MstPartner;
import com.shengyitong.erp.master.entity.MstSku;
import com.shengyitong.erp.master.entity.MstWarehouse;
import com.shengyitong.erp.master.service.MasterDataService;
import com.shengyitong.erp.platform.entity.SysBook;
import com.shengyitong.erp.platform.service.DataScopeService;
import com.shengyitong.erp.platform.service.TenantAdminService;
import com.shengyitong.erp.system.entity.SysInitCash;
import com.shengyitong.erp.system.entity.SysInitInventory;
import com.shengyitong.erp.system.entity.SysInitPartner;
import com.shengyitong.erp.system.mapper.SysInitCashMapper;
import com.shengyitong.erp.system.mapper.SysInitInventoryMapper;
import com.shengyitong.erp.system.mapper.SysInitPartnerMapper;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

/**
 * 三类期初（库存/往来/现金银行）录入、Excel POI 模板与预校验导入、试算汇总及单事务幂等正式启用。
 */
@Service
public class OpeningInitService {

    public record InitInventoryItem(Long warehouseId, Long skuId, BigDecimal initQty, BigDecimal unitCost, String remark) {}
    public record InitPartnerItem(Long partnerId, String direction, LocalDate docDate, BigDecimal initAmount,
                                  BigDecimal otherAmount, BigDecimal preAmount, BigDecimal writtenOffAmount,
                                  BigDecimal preWrittenOffAmount, String remark) {
        public InitPartnerItem(Long partnerId, String direction, BigDecimal initAmount, String remark) {
            this(partnerId, direction, LocalDate.now(), initAmount, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, remark);
        }
    }
    public record InitCashItem(Long accountId, LocalDate initDate, String handlerName, BigDecimal initBalance, String remark) {
        public InitCashItem(Long accountId, BigDecimal initBalance, String remark) {
            this(accountId, LocalDate.now(), null, initBalance, remark);
        }
    }

    public record ImportError(int rowNo, String field, String message) {}
    public record ImportResult(boolean success, int importedCount, List<ImportError> errors) {}

    public record TrialBalanceSummary(
            String initStatus,
            LocalDate initCutoffDate,
            LocalDate lockedUntilDate,
            int inventoryCount,
            BigDecimal inventoryTotalQty,
            BigDecimal inventoryTotalCost,
            int partnerCount,
            BigDecimal arTotal,
            BigDecimal preArTotal,
            BigDecimal apTotal,
            BigDecimal preApTotal,
            int cashCount,
            BigDecimal cashTotalBalance
    ) {}

    private final SysInitInventoryMapper initInventoryMapper;
    private final SysInitPartnerMapper initPartnerMapper;
    private final SysInitCashMapper initCashMapper;
    private final TenantAdminService tenantAdminService;
    private final SystemConfigService systemConfigService;
    private final MasterDataService masterDataService;
    private final StockLedgerService stockLedgerService;
    private final FinanceOpeningLedgerService financeOpeningLedgerService;
    private final IdempotencyService idempotencyService;
    private final AuditLogService auditLogService;
    private final DataScopeService dataScopeService;

    public OpeningInitService(SysInitInventoryMapper initInventoryMapper,
                              SysInitPartnerMapper initPartnerMapper,
                              SysInitCashMapper initCashMapper,
                              TenantAdminService tenantAdminService,
                              SystemConfigService systemConfigService,
                              MasterDataService masterDataService,
                              StockLedgerService stockLedgerService,
                              FinanceOpeningLedgerService financeOpeningLedgerService,
                              IdempotencyService idempotencyService,
                              AuditLogService auditLogService,
                              DataScopeService dataScopeService) {
        this.initInventoryMapper = initInventoryMapper;
        this.initPartnerMapper = initPartnerMapper;
        this.initCashMapper = initCashMapper;
        this.tenantAdminService = tenantAdminService;
        this.systemConfigService = systemConfigService;
        this.masterDataService = masterDataService;
        this.stockLedgerService = stockLedgerService;
        this.financeOpeningLedgerService = financeOpeningLedgerService;
        this.idempotencyService = idempotencyService;
        this.auditLogService = auditLogService;
        this.dataScopeService = dataScopeService;
    }

    // ==================== 1. 三类期初草稿读写 ====================

    public void maskInitInventoryCosts(List<SysInitInventory> rows) {
        if (rows == null || TenantContextHolder.require().canViewInventoryCost()) {
            return;
        }
        for (SysInitInventory row : rows) {
            row.setUnitCost(null);
            row.setTotalCost(null);
        }
    }

    public TrialBalanceSummary maskTrialCosts(TrialBalanceSummary summary) {
        if (summary == null || TenantContextHolder.require().canViewInventoryCost()) {
            return summary;
        }
        return new TrialBalanceSummary(
                summary.initStatus(),
                summary.initCutoffDate(),
                summary.lockedUntilDate(),
                summary.inventoryCount(),
                summary.inventoryTotalQty(),
                null,
                summary.partnerCount(),
                summary.arTotal(),
                summary.preArTotal(),
                summary.apTotal(),
                summary.preApTotal(),
                summary.cashCount(),
                summary.cashTotalBalance());
    }

    public List<SysInitInventory> listInitInventory() {
        return loadAllInitInventory().stream()
                .filter(row -> dataScopeService.warehouseAllowed(row.getWarehouseId()))
                .toList();
    }

    private List<SysInitInventory> loadAllInitInventory() {
        TenantContext ctx = TenantContextHolder.require();
        return initInventoryMapper.selectList(new LambdaQueryWrapper<SysInitInventory>()
                .eq(SysInitInventory::getBookId, ctx.bookId())
                .orderByAsc(SysInitInventory::getWarehouseId, SysInitInventory::getSkuId));
    }

    @Transactional
    public List<SysInitInventory> saveInitInventory(List<InitInventoryItem> items) {
        assertBookNotEnabled();
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        Map<Long, MstWarehouse> whMap = masterDataService.mapWarehousesById();
        Map<Long, MstSku> skuMap = masterDataService.mapSkusById();
        Set<String> seen = new HashSet<>();

        List<SysInitInventory> toInsert = new ArrayList<>();
        if (items != null) {
            for (int i = 0; i < items.size(); i++) {
                InitInventoryItem it = items.get(i);
                if (it.warehouseId() == null) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "第 " + (i + 1) + " 行仓库不存在");
                }
                dataScopeService.assertWarehouse(it.warehouseId());
                if (!whMap.containsKey(it.warehouseId())) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "第 " + (i + 1) + " 行仓库不存在");
                }
                if (it.skuId() == null || !skuMap.containsKey(it.skuId())) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "第 " + (i + 1) + " 行商品不存在");
                }
                if (it.initQty() == null || it.initQty().compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "第 " + (i + 1) + " 行期初数量必须大于 0");
                }
                if (it.unitCost() == null || it.unitCost().compareTo(BigDecimal.ZERO) < 0) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "第 " + (i + 1) + " 行期初成本不能为负");
                }
                String key = it.warehouseId() + ":" + it.skuId();
                if (!seen.add(key)) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "存在重复的仓库×商品期初行");
                }

                BigDecimal qty = it.initQty().setScale(4, RoundingMode.HALF_UP);
                BigDecimal unitCost = it.unitCost().setScale(6, RoundingMode.HALF_UP);
                BigDecimal totalCost = qty.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);

                SysInitInventory row = new SysInitInventory();
                row.setTenantId(ctx.tenantId());
                row.setBookId(ctx.bookId());
                row.setWarehouseId(it.warehouseId());
                row.setSkuId(it.skuId());
                row.setInitQty(qty);
                row.setUnitCost(unitCost);
                row.setTotalCost(totalCost);
                row.setRemark(it.remark());
                row.setVersion(0);
                row.setCreatedBy(ctx.memberId());
                row.setCreatedAt(now);
                row.setUpdatedBy(ctx.memberId());
                row.setUpdatedAt(now);
                toInsert.add(row);
            }
        }

        if (dataScopeService.warehouseUnrestricted()) {
            initInventoryMapper.delete(new LambdaQueryWrapper<SysInitInventory>().eq(SysInitInventory::getBookId, ctx.bookId()));
        } else {
            for (SysInitInventory existing : loadAllInitInventory()) {
                if (dataScopeService.warehouseAllowed(existing.getWarehouseId())) {
                    initInventoryMapper.deleteById(existing.getId());
                }
            }
        }
        for (SysInitInventory row : toInsert) {
            initInventoryMapper.insert(row);
        }
        tenantAdminService.markBookDraftInit();
        auditLogService.append("SYSTEM", "SAVE_INIT_INVENTORY", "INIT_INVENTORY", ctx.bookId(), "COUNT=" + toInsert.size(), null, null);
        return listInitInventory();
    }

    public List<SysInitPartner> listInitPartner() {
        Map<Long, MstPartner> visible = masterDataService.mapPartnersById();
        return loadAllInitPartner().stream()
                .filter(row -> visible.containsKey(row.getPartnerId()))
                .toList();
    }

    private List<SysInitPartner> loadAllInitPartner() {
        TenantContext ctx = TenantContextHolder.require();
        return initPartnerMapper.selectList(new LambdaQueryWrapper<SysInitPartner>()
                .eq(SysInitPartner::getBookId, ctx.bookId())
                .orderByAsc(SysInitPartner::getPartnerId, SysInitPartner::getDirection));
    }

    @Transactional
    public List<SysInitPartner> saveInitPartner(List<InitPartnerItem> items) {
        assertBookNotEnabled();
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        Map<Long, MstPartner> partnerMap = masterDataService.mapPartnersById();
        Set<String> validDirs = Set.of("AR", "PRE_AR", "AP", "PRE_AP");
        Set<String> seen = new HashSet<>();

        List<SysInitPartner> toInsert = new ArrayList<>();
        if (items != null) {
            for (int i = 0; i < items.size(); i++) {
                InitPartnerItem it = items.get(i);
                if (it.partnerId() == null) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "第 " + (i + 1) + " 行往来单位不存在");
                }
                dataScopeService.assertPartnerAccessible(it.partnerId());
                if (!partnerMap.containsKey(it.partnerId())) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "第 " + (i + 1) + " 行往来单位不存在");
                }
                String dir = it.direction() == null ? "" : it.direction().trim().toUpperCase();
                if (!validDirs.contains(dir)) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "第 " + (i + 1) + " 行往来方向仅支持 AR/PRE_AR/AP/PRE_AP");
                }
                if (it.initAmount() == null || it.initAmount().compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "第 " + (i + 1) + " 行期初金额必须大于 0");
                }
                String key = it.partnerId() + ":" + dir;
                if (!seen.add(key)) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "存在重复的往来单位×方向期初行");
                }

                SysInitPartner row = new SysInitPartner();
                row.setTenantId(ctx.tenantId());
                row.setBookId(ctx.bookId());
                row.setPartnerId(it.partnerId());
                row.setDirection(dir);
                row.setDocDate(it.docDate() != null ? it.docDate() : LocalDate.now());
                row.setInitAmount(it.initAmount().setScale(2, RoundingMode.HALF_UP));
                row.setOtherAmount(it.otherAmount() != null ? it.otherAmount().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                row.setPreAmount(it.preAmount() != null ? it.preAmount().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                row.setWrittenOffAmount(it.writtenOffAmount() != null ? it.writtenOffAmount().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                row.setPreWrittenOffAmount(it.preWrittenOffAmount() != null ? it.preWrittenOffAmount().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                row.setRemark(it.remark());
                row.setVersion(0);
                row.setCreatedBy(ctx.memberId());
                row.setCreatedAt(now);
                row.setUpdatedBy(ctx.memberId());
                row.setUpdatedAt(now);
                toInsert.add(row);
            }
        }

        if (dataScopeService.partnerDataUnrestricted()) {
            initPartnerMapper.delete(new LambdaQueryWrapper<SysInitPartner>().eq(SysInitPartner::getBookId, ctx.bookId()));
        } else {
            for (SysInitPartner existing : loadAllInitPartner()) {
                if (partnerMap.containsKey(existing.getPartnerId())) {
                    initPartnerMapper.deleteById(existing.getId());
                }
            }
        }
        for (SysInitPartner row : toInsert) {
            initPartnerMapper.insert(row);
        }
        tenantAdminService.markBookDraftInit();
        auditLogService.append("SYSTEM", "SAVE_INIT_PARTNER", "INIT_PARTNER", ctx.bookId(), "COUNT=" + toInsert.size(), null, null);
        return listInitPartner();
    }

    public List<SysInitCash> listInitCash() {
        TenantContext ctx = TenantContextHolder.require();
        return initCashMapper.selectList(new LambdaQueryWrapper<SysInitCash>()
                .eq(SysInitCash::getBookId, ctx.bookId())
                .orderByAsc(SysInitCash::getAccountId));
    }

    @Transactional
    public List<SysInitCash> saveInitCash(List<InitCashItem> items) {
        assertBookNotEnabled();
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        Map<Long, MstAccount> acctMap = masterDataService.mapAccountsById();
        Set<Long> seen = new HashSet<>();

        List<SysInitCash> toInsert = new ArrayList<>();
        if (items != null) {
            for (int i = 0; i < items.size(); i++) {
                InitCashItem it = items.get(i);
                if (it.accountId() == null || !acctMap.containsKey(it.accountId())) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "第 " + (i + 1) + " 行结算账户不存在");
                }
                if (it.initBalance() == null || it.initBalance().compareTo(BigDecimal.ZERO) < 0) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "第 " + (i + 1) + " 行期初余额不能为负");
                }
                if (!seen.add(it.accountId())) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "存在重复的结算账户期初行");
                }

                SysInitCash row = new SysInitCash();
                row.setTenantId(ctx.tenantId());
                row.setBookId(ctx.bookId());
                row.setAccountId(it.accountId());
                row.setInitDate(it.initDate() != null ? it.initDate() : LocalDate.now());
                row.setHandlerName(it.handlerName());
                row.setInitBalance(it.initBalance().setScale(2, RoundingMode.HALF_UP));
                row.setRemark(it.remark());
                row.setVersion(0);
                row.setCreatedBy(ctx.memberId());
                row.setCreatedAt(now);
                row.setUpdatedBy(ctx.memberId());
                row.setUpdatedAt(now);
                toInsert.add(row);
            }
        }

        initCashMapper.delete(new LambdaQueryWrapper<SysInitCash>().eq(SysInitCash::getBookId, ctx.bookId()));
        for (SysInitCash row : toInsert) {
            initCashMapper.insert(row);
        }
        tenantAdminService.markBookDraftInit();
        auditLogService.append("SYSTEM", "SAVE_INIT_CASH", "INIT_CASH", ctx.bookId(), "COUNT=" + toInsert.size(), null, null);
        return listInitCash();
    }

    // ==================== 2. Apache POI 模板导出 & 全量预校验导入 ====================

    public byte[] generateTemplate(String initType) {
        String type = initType == null ? "" : initType.trim().toUpperCase();
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(type + "_INIT");
            CellStyle headerStyle = wb.createCellStyle();
            Font font = wb.createFont();
            font.setBold(true);
            headerStyle.setFont(font);
            headerStyle.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            String[] headers;
            String[] sample;
            switch (type) {
                case "INVENTORY" -> {
                    headers = new String[]{"仓库编码(必填)", "商品编码(必填)", "期初数量(>0)", "期初单位成本(>=0)", "备注"};
                    sample = new String[]{"WH01", "SP001", "100", "45.00", "盘点结转"};
                }
                case "PARTNER" -> {
                    headers = new String[]{"往来单位编码(必填)", "期初方向(AR/PRE_AR/AP/PRE_AP)", "期初金额(>0)", "备注"};
                    sample = new String[]{"KH-0001", "AR", "12000.00", "上年应收余额"};
                }
                case "CASH" -> {
                    headers = new String[]{"结算账户编码(必填)", "期初余额(>=0)", "备注"};
                    sample = new String[]{"ACC-BANK", "200000.00", "对公账户结转"};
                }
                default -> throw new BizException(ErrorCode.ERR_BAD_REQUEST, "不支持的模板类型: " + initType);
            }

            Row hr = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell c = hr.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, 22 * 256);
            }
            Row sr = sheet.createRow(1);
            for (int i = 0; i < sample.length; i++) {
                sr.createCell(i).setCellValue(sample[i]);
            }
            wb.write(bos);
            return bos.toByteArray();
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.ERR_INTERNAL, "生成 Excel 模板失败: " + e.getMessage());
        }
    }

    @Transactional
    public ImportResult importFromExcel(String initType, InputStream inputStream) {
        assertBookNotEnabled();
        String type = initType == null ? "" : initType.trim().toUpperCase();
        List<ImportError> errors = new ArrayList<>();

        try (Workbook wb = WorkbookFactory.create(inputStream)) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter();
            int lastRow = sheet.getLastRowNum();

            switch (type) {
                case "INVENTORY" -> {
                    Map<String, MstWarehouse> whByCode = masterDataService.mapWarehousesByCode();
                    Map<String, MstSku> skuByCode = masterDataService.mapSkusByCode();
                    Set<String> seen = new HashSet<>();
                    List<InitInventoryItem> items = new ArrayList<>();

                    for (int r = 1; r <= lastRow; r++) {
                        Row row = sheet.getRow(r);
                        if (isBlankRow(row, fmt, 4)) continue;
                        int displayRow = r + 1;

                        String whCode = readCell(row, 0, fmt);
                        String skuCode = readCell(row, 1, fmt);
                        String qtyStr = readCell(row, 2, fmt);
                        String costStr = readCell(row, 3, fmt);
                        String remark = readCell(row, 4, fmt);

                        MstWarehouse wh = whByCode.get(whCode);
                        if (wh == null) errors.add(new ImportError(displayRow, "仓库编码", "仓库编码不存在: " + whCode));
                        MstSku sku = skuByCode.get(skuCode);
                        if (sku == null) errors.add(new ImportError(displayRow, "商品编码", "商品编码不存在: " + skuCode));

                        BigDecimal qty = parseDecimal(qtyStr);
                        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
                            errors.add(new ImportError(displayRow, "期初数量", "期初数量必须为大于 0 的数字"));
                        }
                        BigDecimal unitCost = parseDecimal(costStr);
                        if (unitCost == null || unitCost.compareTo(BigDecimal.ZERO) < 0) {
                            errors.add(new ImportError(displayRow, "期初单位成本", "期初单位成本必须为非负数字"));
                        }

                        if (wh != null && sku != null && !seen.add(wh.getId() + ":" + sku.getId())) {
                            errors.add(new ImportError(displayRow, "仓库×商品", "导入文件内存在重复仓库×商品组合"));
                        }
                        if (wh != null && sku != null && qty != null && unitCost != null) {
                            items.add(new InitInventoryItem(wh.getId(), sku.getId(), qty, unitCost, remark));
                        }
                    }
                    if (!errors.isEmpty()) {
                        return new ImportResult(false, 0, errors);
                    }
                    saveInitInventory(items);
                    return new ImportResult(true, items.size(), List.of());
                }
                case "PARTNER" -> {
                    Map<String, MstPartner> partnerByCode = masterDataService.mapPartnersByCode();
                    Set<String> validDirs = Set.of("AR", "PRE_AR", "AP", "PRE_AP");
                    Set<String> seen = new HashSet<>();
                    List<InitPartnerItem> items = new ArrayList<>();

                    for (int r = 1; r <= lastRow; r++) {
                        Row row = sheet.getRow(r);
                        if (isBlankRow(row, fmt, 3)) continue;
                        int displayRow = r + 1;

                        String code = readCell(row, 0, fmt);
                        String dir = readCell(row, 1, fmt).toUpperCase();
                        String amtStr = readCell(row, 2, fmt);
                        String remark = readCell(row, 3, fmt);

                        MstPartner p = partnerByCode.get(code);
                        if (p == null) errors.add(new ImportError(displayRow, "往来单位编码", "往来单位编码不存在: " + code));
                        if (!validDirs.contains(dir)) {
                            errors.add(new ImportError(displayRow, "期初方向", "仅允许 AR/PRE_AR/AP/PRE_AP，当前: " + dir));
                        }
                        BigDecimal amt = parseDecimal(amtStr);
                        if (amt == null || amt.compareTo(BigDecimal.ZERO) <= 0) {
                            errors.add(new ImportError(displayRow, "期初金额", "期初金额必须为大于 0 的数字"));
                        }
                        if (p != null && validDirs.contains(dir) && !seen.add(p.getId() + ":" + dir)) {
                            errors.add(new ImportError(displayRow, "往来×方向", "导入文件内存在重复往来单位×方向组合"));
                        }
                        if (p != null && validDirs.contains(dir) && amt != null) {
                            items.add(new InitPartnerItem(p.getId(), dir, amt, remark));
                        }
                    }
                    if (!errors.isEmpty()) {
                        return new ImportResult(false, 0, errors);
                    }
                    saveInitPartner(items);
                    return new ImportResult(true, items.size(), List.of());
                }
                case "CASH" -> {
                    Map<String, MstAccount> acctByCode = masterDataService.mapAccountsByCode();
                    Set<Long> seen = new HashSet<>();
                    List<InitCashItem> items = new ArrayList<>();

                    for (int r = 1; r <= lastRow; r++) {
                        Row row = sheet.getRow(r);
                        if (isBlankRow(row, fmt, 2)) continue;
                        int displayRow = r + 1;

                        String code = readCell(row, 0, fmt);
                        String balStr = readCell(row, 1, fmt);
                        String remark = readCell(row, 2, fmt);

                        MstAccount acct = acctByCode.get(code);
                        if (acct == null) errors.add(new ImportError(displayRow, "结算账户编码", "结算账户编码不存在: " + code));
                        BigDecimal bal = parseDecimal(balStr);
                        if (bal == null || bal.compareTo(BigDecimal.ZERO) < 0) {
                            errors.add(new ImportError(displayRow, "期初余额", "期初余额必须为非负数字"));
                        }
                        if (acct != null && !seen.add(acct.getId())) {
                            errors.add(new ImportError(displayRow, "结算账户", "导入文件内存在重复结算账户"));
                        }
                        if (acct != null && bal != null) {
                            items.add(new InitCashItem(acct.getId(), bal, remark));
                        }
                    }
                    if (!errors.isEmpty()) {
                        return new ImportResult(false, 0, errors);
                    }
                    saveInitCash(items);
                    return new ImportResult(true, items.size(), List.of());
                }
                default -> throw new BizException(ErrorCode.ERR_BAD_REQUEST, "不支持的期初导入类型: " + initType);
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "解析 Excel 文件失败: " + e.getMessage());
        }
    }

    // ==================== 3. 试算汇总 ====================

    public TrialBalanceSummary getTrialBalance() {
        SysBook book = tenantAdminService.getCurrentBook();
        List<SysInitInventory> invList = listInitInventory();
        List<SysInitPartner> partnerList = listInitPartner();
        List<SysInitCash> cashList = listInitCash();

        BigDecimal invQty = invList.stream().map(SysInitInventory::getInitQty)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
        BigDecimal invCost = invList.stream().map(SysInitInventory::getTotalCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);

        BigDecimal ar = sumPartner(partnerList, "AR");
        BigDecimal preAr = sumPartner(partnerList, "PRE_AR");
        BigDecimal ap = sumPartner(partnerList, "AP");
        BigDecimal preAp = sumPartner(partnerList, "PRE_AP");

        BigDecimal cashTotal = cashList.stream().map(SysInitCash::getInitBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);

        return new TrialBalanceSummary(
                book.getInitStatus(),
                book.getInitCutoffDate(),
                book.getLockedUntilDate(),
                invList.size(), invQty, invCost,
                partnerList.size(), ar, preAr, ap, preAp,
                cashList.size(), cashTotal
        );
    }

    // ==================== 4. 单事务幂等正式启用 ====================

    @Transactional
    public TrialBalanceSummary enableBook(LocalDate initCutoffDate, String idemKey) {
        if (initCutoffDate == null) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "请指定期初启用截止日期");
        }
        TenantContext ctx = TenantContextHolder.require();
        return idempotencyService.execute(idemKey, "ENABLE_BOOK_" + ctx.bookId(), TrialBalanceSummary.class,
                () -> doEnableBook(initCutoffDate));
    }

    private TrialBalanceSummary doEnableBook(LocalDate cutoffDate) {
        dataScopeService.assertOpeningPostingUnrestricted();
        TenantContext ctx = TenantContextHolder.require();
        // 1) 锁定账套行，防并发重复启用，推进为 ENABLED & locked_until_date = cutoffDate
        tenantAdminService.markBookEnabled(cutoffDate);

        // 2) 库存期初正式写入 inv_stock_balance + inv_stock_ledger (INIT)
        List<SysInitInventory> invRows = loadAllInitInventory();
        if (!invRows.isEmpty()) {
            List<StockLedgerService.InboundMutation> mutations = invRows.stream()
                    .map(r -> new StockLedgerService.InboundMutation(
                            r.getId(), r.getWarehouseId(), r.getSkuId(),
                            r.getInitQty(), r.getUnitCost(), r.getTotalCost()))
                    .toList();
            stockLedgerService.postInboundBatch(cutoffDate, "INIT", ctx.bookId(), "INIT-INV-" + cutoffDate, mutations);
        }

        // 3) 往来期初正式写入 fin_partner_balance + fin_ar_ap_bill (AR/AP)
        List<SysInitPartner> partnerRows = loadAllInitPartner();
        if (!partnerRows.isEmpty()) {
            List<FinanceOpeningLedgerService.OpeningPartnerItem> pItems = partnerRows.stream()
                    .map(r -> new FinanceOpeningLedgerService.OpeningPartnerItem(
                            r.getId(), r.getPartnerId(), r.getDirection(), r.getInitAmount(), r.getRemark()))
                    .toList();
            financeOpeningLedgerService.applyOpeningPartners(cutoffDate, pItems);
        }

        // 4) 资金期初正式写入 fin_account_balance + fin_cash_ledger (INIT)
        List<SysInitCash> cashRows = listInitCash();
        if (!cashRows.isEmpty()) {
            List<FinanceOpeningLedgerService.OpeningCashItem> cItems = cashRows.stream()
                    .map(r -> new FinanceOpeningLedgerService.OpeningCashItem(
                            r.getId(), r.getAccountId(), r.getInitBalance(), r.getRemark()))
                    .toList();
            financeOpeningLedgerService.applyOpeningCash(cutoffDate, cItems);
        }

        // 5) 冻结全部 AFTER_INIT 选项
        systemConfigService.freezeAfterInitOptions();

        // 6) 记录审计日志
        TrialBalanceSummary summary = getTrialBalance();
        auditLogService.append("SYSTEM", "ENABLE_BOOK", "SYS_BOOK", ctx.bookId(),
                "CUTOFF=" + cutoffDate, null, summary);
        return summary;
    }

    private void assertBookNotEnabled() {
        SysBook book = tenantAdminService.getCurrentBook();
        if ("ENABLED".equals(book.getInitStatus())) {
            throw new BizException(ErrorCode.ERR_BOOK_ALREADY_ENABLED);
        }
    }

    private BigDecimal sumPartner(List<SysInitPartner> list, String dir) {
        return list.stream()
                .filter(p -> dir.equals(p.getDirection()))
                .map(SysInitPartner::getInitAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private boolean isBlankRow(Row row, DataFormatter fmt, int cols) {
        if (row == null) return true;
        for (int i = 0; i < cols; i++) {
            String val = readCell(row, i, fmt);
            if (!val.isEmpty()) return false;
        }
        return true;
    }

    private String readCell(Row row, int idx, DataFormatter fmt) {
        Cell cell = row.getCell(idx);
        if (cell == null) return "";
        return fmt.formatCellValue(cell).trim();
    }

    private BigDecimal parseDecimal(String str) {
        if (str == null || str.isBlank()) return null;
        try {
            return new BigDecimal(str.replace(",", "").trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
