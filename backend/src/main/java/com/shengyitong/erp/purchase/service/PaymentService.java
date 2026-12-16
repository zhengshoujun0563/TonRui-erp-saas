package com.shengyitong.erp.purchase.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shengyitong.erp.common.api.BizException;
import com.shengyitong.erp.common.api.ErrorCode;
import com.shengyitong.erp.common.api.PageResult;
import com.shengyitong.erp.common.audit.AuditLogService;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.common.idempotency.IdempotencyService;
import com.shengyitong.erp.document.service.DraftRestoreHandler;
import com.shengyitong.erp.document.service.RecycleBinService;
import com.shengyitong.erp.finance.entity.FinArApBill;
import com.shengyitong.erp.finance.entity.FinPayment;
import com.shengyitong.erp.finance.entity.FinPaymentAlloc;
import com.shengyitong.erp.finance.mapper.FinArApBillMapper;
import com.shengyitong.erp.finance.mapper.FinPaymentAllocMapper;
import com.shengyitong.erp.finance.mapper.FinPaymentMapper;
import com.shengyitong.erp.finance.service.FinanceTradeService;
import com.shengyitong.erp.master.entity.MstAccount;
import com.shengyitong.erp.master.entity.MstPartner;
import com.shengyitong.erp.master.mapper.MstAccountMapper;
import com.shengyitong.erp.master.mapper.MstPartnerMapper;
import com.shengyitong.erp.platform.service.AuthService;
import com.shengyitong.erp.platform.service.DataScopeService;
import com.shengyitong.erp.platform.service.TenantAdminService;
import com.shengyitong.erp.purchase.PurchaseAmounts;
import com.shengyitong.erp.system.service.CodeGeneratorService;
import com.shengyitong.erp.system.service.PendingAuditChecker;
import com.shengyitong.erp.system.service.SystemConfigService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

@Service
public class PaymentService implements DraftRestoreHandler, PendingAuditChecker {

    public record AllocInput(Long billId, BigDecimal amount) {}

    public record SaveInput(String docNo, LocalDate bizDate, Long partnerId, Long accountId, String paymentKind,
                            BigDecimal amount, String remark, Integer version, List<AllocInput> allocs) {}

    public record DocDetail(FinPayment header, List<FinPaymentAlloc> allocs, boolean partialPermissionReadonly) {}

    private final FinPaymentMapper paymentMapper;
    private final FinPaymentAllocMapper allocMapper;
    private final FinArApBillMapper billMapper;
    private final MstPartnerMapper partnerMapper;
    private final MstAccountMapper accountMapper;
    private final FinanceTradeService financeTradeService;
    private final AuthService authService;
    private final TenantAdminService tenantAdminService;
    private final RecycleBinService recycleBinService;
    private final IdempotencyService idempotencyService;
    private final AuditLogService auditLogService;
    private final CodeGeneratorService codeGeneratorService;
    private final ObjectProvider<SystemConfigService> systemConfigServiceProvider;
    private final PurchaseAccess purchaseAccess;

    public PaymentService(FinPaymentMapper paymentMapper, FinPaymentAllocMapper allocMapper, FinArApBillMapper billMapper,
                          MstPartnerMapper partnerMapper, MstAccountMapper accountMapper, FinanceTradeService financeTradeService,
                          AuthService authService, TenantAdminService tenantAdminService, RecycleBinService recycleBinService,
                          IdempotencyService idempotencyService, AuditLogService auditLogService,
                          CodeGeneratorService codeGeneratorService, ObjectProvider<SystemConfigService> systemConfigServiceProvider,
                          PurchaseAccess purchaseAccess) {
        this.paymentMapper = paymentMapper;
        this.allocMapper = allocMapper;
        this.billMapper = billMapper;
        this.partnerMapper = partnerMapper;
        this.accountMapper = accountMapper;
        this.financeTradeService = financeTradeService;
        this.authService = authService;
        this.tenantAdminService = tenantAdminService;
        this.recycleBinService = recycleBinService;
        this.idempotencyService = idempotencyService;
        this.auditLogService = auditLogService;
        this.codeGeneratorService = codeGeneratorService;
        this.systemConfigServiceProvider = systemConfigServiceProvider;
        this.purchaseAccess = purchaseAccess;
    }

    @Override
    public boolean supports(String docType) {
        return "FIN_PAYMENT".equals(docType) || "FIN_PRE_AP_OFFSET".equals(docType);
    }

    @Override
    public long countPendingAudit(Long tenantId, Long bookId) {
        Long pay = paymentMapper.selectCount(pending(bookId, "FIN_PAYMENT"));
        Long offset = paymentMapper.selectCount(pending(bookId, "FIN_PRE_AP_OFFSET"));
        return (pay == null ? 0 : pay) + (offset == null ? 0 : offset);
    }

    private LambdaQueryWrapper<FinPayment> pending(Long bookId, String kind) {
        String statusType = "FIN_PRE_AP_OFFSET".equals(kind) ? "PREPAY_OFFSET" : "PAYMENT";
        return new LambdaQueryWrapper<FinPayment>()
                .eq(FinPayment::getBookId, bookId)
                .eq(FinPayment::getPaymentKind, statusType)
                .eq(FinPayment::getStatus, "PENDING_AUDIT")
                .isNull(FinPayment::getDeletedAt);
    }

    public PageResult<FinPayment> page(long page, long size, String status) {
        TenantContext ctx = TenantContextHolder.require();
        LambdaQueryWrapper<FinPayment> qw = new LambdaQueryWrapper<FinPayment>()
                .eq(FinPayment::getBookId, ctx.bookId())
                .isNull(FinPayment::getDeletedAt)
                .orderByDesc(FinPayment::getBizDate)
                .orderByDesc(FinPayment::getId);
        if (status != null && !status.isBlank()) {
            qw.eq(FinPayment::getStatus, status);
        }
        if (purchaseAccess.listUnrestricted()) {
            Page<FinPayment> result = paymentMapper.selectPage(new Page<>(page, size), qw);
            return new PageResult<>(result.getRecords(), result.getTotal(), page, size);
        }
        List<FinPayment> visible = new ArrayList<>();
        for (FinPayment header : paymentMapper.selectList(qw)) {
            if (purchaseAccess.access(header.getCreatedBy(), List.of(), header.getPartnerId()) == DataScopeService.DocAccess.HIDDEN) {
                continue;
            }
            visible.add(header);
        }
        return PurchaseAccess.manualPage(visible, page, size);
    }

    public List<FinArApBill> openBills(Long partnerId) {
        TenantContext ctx = TenantContextHolder.require();
        purchaseAccess.assertCanCreatePayment(partnerId);
        return billMapper.selectList(new LambdaQueryWrapper<FinArApBill>()
                .eq(FinArApBill::getBookId, ctx.bookId())
                .eq(FinArApBill::getPartnerId, partnerId)
                .eq(FinArApBill::getBillType, "AP")
                .gt(FinArApBill::getUnsettledAmount, BigDecimal.ZERO)
                .ne(FinArApBill::getStatus, "CANCELLED")
                .orderByAsc(FinArApBill::getBizDate));
    }

    public DocDetail getDetail(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        FinPayment header = requireAlive(ctx.bookId(), id);
        if (purchaseAccess.access(header.getCreatedBy(), List.of(), header.getPartnerId()) == DataScopeService.DocAccess.HIDDEN) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "付款单不存在");
        }
        return new DocDetail(header, allocsOf(ctx.bookId(), id), false);
    }

    @Transactional
    public DocDetail createDraft(SaveInput input) {
        TenantContext ctx = TenantContextHolder.require();
        Prepared prepared = prepare(ctx, input);
        assertDocTypeOpen("PREPAY_OFFSET".equals(prepared.kind()) ? "FIN_PRE_AP_OFFSET" : "FIN_PAYMENT");
        purchaseAccess.assertCanCreatePayment(input.partnerId());
        authService.assertDateNotLocked(input.bizDate());
        FinPayment header = new FinPayment();
        header.setTenantId(ctx.tenantId());
        header.setBookId(ctx.bookId());
        header.setDocNo(input.docNo() != null && !input.docNo().isBlank() ? input.docNo().trim()
                : codeGeneratorService.nextCode("DOCUMENT", prepared.kind().equals("PREPAY_OFFSET") ? "FIN_PRE_AP_OFFSET" : "FIN_PAYMENT", input.bizDate()));
        header.setStatus("DRAFT");
        header.setCreatedBy(ctx.memberId());
        header.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        header.setUpdatedAt(header.getCreatedAt());
        header.setVersion(0);
        fill(header, input, prepared);
        paymentMapper.insert(header);
        for (FinPaymentAlloc alloc : prepared.allocs()) {
            alloc.setPaymentId(header.getId());
            allocMapper.insert(alloc);
        }
        auditLogService.append("FINANCE", "CREATE", header.getPaymentKind(), header.getId(), header.getDocNo(), null, header);
        return new DocDetail(header, prepared.allocs(), false);
    }

    @Transactional
    public DocDetail updateDraft(Long id, SaveInput input) {
        TenantContext ctx = TenantContextHolder.require();
        FinPayment header = paymentMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null || !"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅草稿付款单可修改");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(), header.getPartnerId());
        Prepared prepared = prepare(ctx, input);
        purchaseAccess.assertCanCreatePayment(input.partnerId());
        authService.assertDateNotLocked(input.bizDate());
        if (input.version() != null && !input.version().equals(header.getVersion())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "单据已被他人修改，请刷新后重试");
        }
        fill(header, input, prepared);
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        paymentMapper.updateById(header);
        allocMapper.delete(new LambdaQueryWrapper<FinPaymentAlloc>().eq(FinPaymentAlloc::getBookId, ctx.bookId()).eq(FinPaymentAlloc::getPaymentId, id));
        for (FinPaymentAlloc alloc : prepared.allocs()) {
            alloc.setPaymentId(header.getId());
            allocMapper.insert(alloc);
        }
        return new DocDetail(header, prepared.allocs(), false);
    }

    @Transactional
    public DocDetail submit(Long id, String idemKey) {
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        TenantContext ctx = TenantContextHolder.require();
        FinPayment header = paymentMapper.selectById(id);
        if (header == null || !ctx.bookId().equals(header.getBookId())) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "付款单不存在");
        }
        String auditType = "PREPAY_OFFSET".equals(header.getPaymentKind()) ? "FIN_PRE_AP_OFFSET" : "FIN_PAYMENT";
        assertDocTypeOpen(auditType);
        if (cfg == null || !cfg.isAuditEnabled(auditType)) {
            return post(id, idemKey);
        }
        header = paymentMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null || !"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅草稿可提交审核");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        header.setStatus("PENDING_AUDIT");
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        paymentMapper.updateById(header);
        return getDetail(id);
    }

    @Transactional
    public void deleteDraft(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        FinPayment header = paymentMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "付款单不存在");
        }
        if (!"DRAFT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_POSTED_DOC_DELETE_FORBIDDEN);
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(), header.getPartnerId());
        header.setDeletedAt(LocalDateTime.now(ZoneOffset.UTC));
        header.setUpdatedAt(header.getDeletedAt());
        paymentMapper.updateById(header);
        String docType = "PREPAY_OFFSET".equals(header.getPaymentKind()) ? "FIN_PRE_AP_OFFSET" : "FIN_PAYMENT";
        recycleBinService.recordDraftDeletion("FINANCE", docType, header.getId(), header.getDocNo(), header.getBizDate(), header.getAmount());
    }

    @Transactional
    public DocDetail post(Long id, String idemKey) {
        return idempotencyService.execute(idemKey, "POST_FIN_PAYMENT_" + id, DocDetail.class, () -> doPost(id));
    }

    @Transactional
    public DocDetail unpost(Long id, String idemKey) {
        return idempotencyService.execute(idemKey, "UNPOST_FIN_PAYMENT_" + id, DocDetail.class, () -> doUnpost(id));
    }

    private DocDetail doPost(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        if (!"ENABLED".equals(tenantAdminService.getCurrentBook().getInitStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "账套尚未正式启用，不能过账");
        }
        FinPayment header = paymentMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "付款单不存在");
        }
        assertDocTypeOpen("PREPAY_OFFSET".equals(header.getPaymentKind()) ? "FIN_PRE_AP_OFFSET" : "FIN_PAYMENT");
        if (!"DRAFT".equals(header.getStatus()) && !"PENDING_AUDIT".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "当前单据状态不允许过账");
        }
        List<FinPaymentAlloc> allocs = allocsOf(ctx.bookId(), id);
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        List<FinanceTradeService.Alloc> trade = allocs.stream()
                .map(a -> new FinanceTradeService.Alloc(a.getBillId(), a.getAmount())).toList();
        if ("PREPAY_OFFSET".equals(header.getPaymentKind())) {
            financeTradeService.applyPrepayOffset(header.getPartnerId(), header.getAmount(), trade);
        } else {
            financeTradeService.applyCashPayment(header.getPartnerId(), header.getAccountId(), header.getAmount(), trade,
                    "FIN_PAYMENT", header.getId(), header.getDocNo(), header.getBizDate());
        }
        header.setStatus("POSTED");
        header.setPostedBy(ctx.memberId());
        header.setPostedAt(LocalDateTime.now(ZoneOffset.UTC));
        header.setUpdatedAt(header.getPostedAt());
        paymentMapper.updateById(header);
        auditLogService.append("FINANCE", "POST", header.getPaymentKind(), header.getId(), header.getDocNo(), null, header);
        return new DocDetail(header, allocs, false);
    }

    private DocDetail doUnpost(Long id) {
        TenantContext ctx = TenantContextHolder.require();
        FinPayment header = paymentMapper.selectForUpdate(ctx.tenantId(), ctx.bookId(), id);
        if (header == null || header.getDeletedAt() != null || !"POSTED".equals(header.getStatus())) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "仅已过账付款单可反审核");
        }
        List<FinPaymentAlloc> allocs = allocsOf(ctx.bookId(), id);
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(), header.getPartnerId());
        authService.assertDateNotLocked(header.getBizDate());
        List<FinanceTradeService.Alloc> trade = allocs.stream()
                .map(a -> new FinanceTradeService.Alloc(a.getBillId(), a.getAmount())).toList();
        if ("PREPAY_OFFSET".equals(header.getPaymentKind())) {
            financeTradeService.reversePrepayOffset(header.getPartnerId(), header.getAmount(), trade);
        } else {
            financeTradeService.reverseCashPayment(header.getPartnerId(), header.getAccountId(), header.getAmount(), trade,
                    "FIN_PAYMENT_UNPOST", header.getId(), header.getDocNo(), header.getBizDate());
        }
        header.setStatus("DRAFT");
        header.setPostedAt(null);
        header.setPostedBy(null);
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        paymentMapper.updateById(header);
        auditLogService.append("FINANCE", "UNPOST", header.getPaymentKind(), header.getId(), header.getDocNo(), null, header);
        return new DocDetail(header, allocs, false);
    }

    @Override
    public void restoreDraft(Long docId) {
        TenantContext ctx = TenantContextHolder.require();
        FinPayment header = paymentMapper.selectOne(new LambdaQueryWrapper<FinPayment>()
                .eq(FinPayment::getBookId, ctx.bookId()).eq(FinPayment::getId, docId));
        if (header == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "付款单不存在");
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(), header.getPartnerId());
        header.setDeletedAt(null);
        header.setStatus("DRAFT");
        header.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        paymentMapper.updateById(header);
    }

    @Override
    public void purgeDraft(Long docId) {
        TenantContext ctx = TenantContextHolder.require();
        FinPayment header = paymentMapper.selectOne(new LambdaQueryWrapper<FinPayment>()
                .eq(FinPayment::getBookId, ctx.bookId()).eq(FinPayment::getId, docId));
        if (header == null) {
            return;
        }
        purchaseAccess.assertMutable(header.getCreatedBy(), List.of(), header.getPartnerId());
        allocMapper.delete(new LambdaQueryWrapper<FinPaymentAlloc>().eq(FinPaymentAlloc::getBookId, ctx.bookId()).eq(FinPaymentAlloc::getPaymentId, docId));
        paymentMapper.deleteById(docId);
    }

    private record Prepared(String kind, List<FinPaymentAlloc> allocs, BigDecimal allocated, BigDecimal prepay) {}

    private Prepared prepare(TenantContext ctx, SaveInput input) {
        if (input.bizDate() == null || input.partnerId() == null || input.amount() == null || input.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "日期、供应商和付款金额不能为空");
        }
        MstPartner partner = partnerMapper.selectById(input.partnerId());
        if (partner == null || (!"SUPPLIER".equals(partner.getPartnerRole()) && !"BOTH".equals(partner.getPartnerRole()))) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "付款只能选择供应商");
        }
        String kind = input.paymentKind() == null || input.paymentKind().isBlank() ? "PAYMENT" : input.paymentKind().trim().toUpperCase();
        if (!"PAYMENT".equals(kind) && !"PREPAY_OFFSET".equals(kind)) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "付款类型不合法");
        }
        if ("PAYMENT".equals(kind)) {
            if (input.accountId() == null) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "付款账户不能为空");
            }
            MstAccount account = accountMapper.selectById(input.accountId());
            if (account == null || !"ENABLED".equals(account.getStatus())) {
                throw new BizException(ErrorCode.ERR_BAD_REQUEST, "结算账户不存在或已停用");
            }
        }
        BigDecimal pay = PurchaseAmounts.money(input.amount());
        BigDecimal allocated = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<FinPaymentAlloc> allocs = new ArrayList<>();
        if (input.allocs() != null) {
            for (AllocInput in : input.allocs()) {
                if (in.billId() == null || in.amount() == null || in.amount().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                FinArApBill bill = billMapper.selectOne(new LambdaQueryWrapper<FinArApBill>()
                        .eq(FinArApBill::getBookId, ctx.bookId()).eq(FinArApBill::getId, in.billId()));
                if (bill == null || !input.partnerId().equals(bill.getPartnerId()) || !"AP".equals(bill.getBillType())) {
                    throw new BizException(ErrorCode.ERR_BAD_REQUEST, "核销目标不是该供应商的应付单");
                }
                FinPaymentAlloc alloc = new FinPaymentAlloc();
                alloc.setTenantId(ctx.tenantId());
                alloc.setBookId(ctx.bookId());
                alloc.setBillId(in.billId());
                alloc.setAmount(PurchaseAmounts.money(in.amount()));
                allocs.add(alloc);
                allocated = allocated.add(alloc.getAmount());
            }
        }
        if (allocated.compareTo(pay) > 0) {
            throw new BizException(ErrorCode.ERR_OVER_WRITEOFF, "核销合计不能超过付款金额");
        }
        if ("PREPAY_OFFSET".equals(kind) && allocated.compareTo(pay) != 0) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "预付冲应付必须全额核销到应付单");
        }
        return new Prepared(kind, allocs, allocated, pay.subtract(allocated));
    }

    private void fill(FinPayment header, SaveInput input, Prepared prepared) {
        header.setBizDate(input.bizDate());
        header.setPartnerId(input.partnerId());
        header.setAccountId("PREPAY_OFFSET".equals(prepared.kind()) ? null : input.accountId());
        header.setPaymentKind(prepared.kind());
        header.setAmount(PurchaseAmounts.money(input.amount()));
        header.setAllocatedAmount(prepared.allocated());
        header.setPrepayAmount(prepared.prepay());
        header.setRemark(input.remark());
    }

    private FinPayment requireAlive(Long bookId, Long id) {
        FinPayment header = paymentMapper.selectOne(new LambdaQueryWrapper<FinPayment>()
                .eq(FinPayment::getBookId, bookId).eq(FinPayment::getId, id).isNull(FinPayment::getDeletedAt));
        if (header == null) {
            throw new BizException(ErrorCode.ERR_NOT_FOUND, "付款单不存在");
        }
        return header;
    }

    private List<FinPaymentAlloc> allocsOf(Long bookId, Long paymentId) {
        return allocMapper.selectList(new LambdaQueryWrapper<FinPaymentAlloc>()
                .eq(FinPaymentAlloc::getBookId, bookId).eq(FinPaymentAlloc::getPaymentId, paymentId));
    }

    private void assertDocTypeOpen(String internalDocType) {
        SystemConfigService cfg = systemConfigServiceProvider.getIfAvailable();
        if (cfg != null) {
            cfg.assertDocTypeOpen(internalDocType);
        }
    }
}
