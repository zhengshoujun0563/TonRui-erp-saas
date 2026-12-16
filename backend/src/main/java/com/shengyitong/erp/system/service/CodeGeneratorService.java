package com.shengyitong.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import com.shengyitong.erp.system.entity.SysCodeRule;
import com.shengyitong.erp.system.mapper.SysCodeRuleMapper;
import com.shengyitong.erp.system.mapper.SysCodeSequenceMapper;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 并发防重单据/档案编码生成器（SYS-19 / SYS-20 / BR-SYS-006）。
 * 基于 MySQL 原子 INSERT ... ON DUPLICATE KEY UPDATE + LAST_INSERT_ID() + REQUIRES_NEW 独立事务，
 * 配合瞬态死锁重试，允许跳号，绝对禁止重号。
 */
@Service
public class CodeGeneratorService {

    private static final DateTimeFormatter FMT_DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter FMT_MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private final SysCodeRuleMapper ruleMapper;
    private final SysCodeSequenceMapper sequenceMapper;
    private final TransactionTemplate requiresNewTx;

    public CodeGeneratorService(SysCodeRuleMapper ruleMapper,
                                SysCodeSequenceMapper sequenceMapper,
                                PlatformTransactionManager txManager) {
        this.ruleMapper = ruleMapper;
        this.sequenceMapper = sequenceMapper;
        this.requiresNewTx = new TransactionTemplate(txManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public String codingMode(String targetCategory, String targetType) {
        TenantContext ctx = TenantContextHolder.require();
        SysCodeRule rule = findRule(ctx.bookId(), targetCategory, targetType);
        if (rule == null || rule.getCodingMode() == null || rule.getCodingMode().isBlank()) {
            return "AUTO";
        }
        return rule.getCodingMode();
    }

    public String nextCode(String targetCategory, String targetType, LocalDate bizDate) {
        TenantContext ctx = TenantContextHolder.require();
        LocalDate date = bizDate != null ? bizDate : LocalDate.now();
        SysCodeRule rule = findRule(ctx.bookId(), targetCategory, targetType);

        String sep = rule != null && rule.getSepChar() != null ? rule.getSepChar() : "-";
        int seqLen = rule != null && rule.getSeqLength() != null ? Math.max(3, Math.min(8, rule.getSeqLength())) : 4;
        long seqStart = rule != null && rule.getSeqStart() != null ? rule.getSeqStart() : 1L;
        String resetCycle = rule != null && rule.getResetCycle() != null ? rule.getResetCycle() : ("DOCUMENT".equals(targetCategory) ? "DAY" : "NEVER");

        String periodKey = switch (resetCycle) {
            case "DAY" -> date.format(FMT_DAY);
            case "MONTH" -> date.format(FMT_MONTH);
            default -> "ALL";
        };
        String ruleCode = targetCategory + ":" + targetType;

        long nextVal = incrementAtomically(ctx.tenantId(), ctx.bookId(), ruleCode, periodKey, seqStart);
        String seqStr = String.format("%0" + seqLen + "d", nextVal);

        if (rule == null) {
            String fallbackPrefix = fallbackPrefix(targetType);
            return "DOCUMENT".equals(targetCategory)
                    ? fallbackPrefix + sep + date.format(FMT_DAY) + sep + seqStr
                    : fallbackPrefix + sep + seqStr;
        }

        List<String> parts = new ArrayList<>();
        appendPrefix(parts, rule.getPrefix1Type(), rule.getPrefix1Val(), date);
        appendPrefix(parts, rule.getPrefix2Type(), rule.getPrefix2Val(), date);
        appendPrefix(parts, rule.getPrefix3Type(), rule.getPrefix3Val(), date);
        parts.add(seqStr);
        return String.join(sep, parts);
    }

    public String previewSample(SysCodeRule rule) {
        LocalDate date = LocalDate.now();
        String sep = rule.getSepChar() == null ? "-" : rule.getSepChar();
        int seqLen = rule.getSeqLength() == null ? 4 : Math.max(3, Math.min(8, rule.getSeqLength()));
        int start = rule.getSeqStart() == null ? 1 : rule.getSeqStart();
        List<String> parts = new ArrayList<>();
        appendPrefix(parts, rule.getPrefix1Type(), rule.getPrefix1Val(), date);
        appendPrefix(parts, rule.getPrefix2Type(), rule.getPrefix2Val(), date);
        appendPrefix(parts, rule.getPrefix3Type(), rule.getPrefix3Val(), date);
        parts.add(String.format("%0" + seqLen + "d", start));
        return String.join(sep, parts);
    }

    private SysCodeRule findRule(Long bookId, String targetCategory, String targetType) {
        return ruleMapper.selectOne(new LambdaQueryWrapper<SysCodeRule>()
                .eq(SysCodeRule::getBookId, bookId)
                .eq(SysCodeRule::getTargetCategory, targetCategory)
                .eq(SysCodeRule::getTargetType, targetType));
    }

    private void appendPrefix(List<String> parts, String type, String val, LocalDate date) {
        if (type == null || "EMPTY".equalsIgnoreCase(type)) {
            return;
        }
        if ("FIXED".equalsIgnoreCase(type) && val != null && !val.isBlank()) {
            parts.add(val.trim());
        } else if ("DATE".equalsIgnoreCase(type)) {
            String pattern = "YYYYMM".equalsIgnoreCase(val) ? "yyyyMM" : "yyyyMMdd";
            parts.add(date.format(DateTimeFormatter.ofPattern(pattern)));
        }
    }

    private long incrementAtomically(Long tenantId, Long bookId, String ruleCode, String periodKey, long seqStart) {
        for (int attempt = 0; attempt < 6; attempt++) {
            try {
                Long val = requiresNewTx.execute(status -> {
                    LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
                    sequenceMapper.upsertAndIncrement(IdWorker.getId(), tenantId, bookId, ruleCode, periodKey, seqStart, now);
                    return sequenceMapper.selectLastInsertId();
                });
                if (val != null && val > 0) {
                    return val;
                }
            } catch (DeadlockLoserDataAccessException ignored) {
                // MySQL 首次并发唯一键插入极端情况下如触发瞬态死锁，独立事务自动重试
            }
        }
        throw new IllegalStateException("并发取号重试超限：" + ruleCode);
    }

    private String fallbackPrefix(String targetType) {
        return switch (targetType) {
            case "INV_OTHER_IN" -> "OIN";
            case "PO" -> "PO";
            case "PUR_RECEIPT" -> "PS";
            case "PUR_RETURN" -> "PT";
            case "FIN_PAYMENT" -> "FK";
            case "FIN_PRE_AP_OFFSET" -> "YF";
            case "SKU" -> "SKU";
            case "PARTNER" -> "PT";
            case "WAREHOUSE" -> "WH";
            case "ACCOUNT" -> "ACC";
            case "EMPLOYEE" -> "EMP";
            default -> targetType.length() > 4 ? targetType.substring(0, 4) : targetType;
        };
    }
}
