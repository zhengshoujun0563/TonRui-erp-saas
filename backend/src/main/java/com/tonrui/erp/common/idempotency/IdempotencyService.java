package com.tonrui.erp.common.idempotency;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tonrui.erp.common.api.BizException;
import com.tonrui.erp.common.api.ErrorCode;
import com.tonrui.erp.common.context.TenantContext;
import com.tonrui.erp.common.context.TenantContextHolder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.function.Supplier;

/**
 * 基于 sys_idempotency_key 唯一索引的强一致幂等防重服务（ADR-003）。
 */
@Service
public class IdempotencyService {

    private final SysIdempotencyKeyMapper mapper;
    private final ObjectMapper objectMapper;

    public IdempotencyService(SysIdempotencyKeyMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    public <T> T execute(String idemKey, String bizAction, Class<T> responseType, Supplier<T> action) {
        if (idemKey == null || idemKey.isBlank()) {
            throw new BizException(ErrorCode.ERR_BAD_REQUEST, "缺少必填请求头 Idempotency-Key");
        }
        TenantContext ctx = TenantContextHolder.require();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        SysIdempotencyKey record = new SysIdempotencyKey();
        record.setTenantId(ctx.tenantId());
        record.setBookId(ctx.bookId());
        record.setIdemKey(idemKey);
        record.setBizAction(bizAction);
        record.setRequestHash(bizAction);
        record.setStatus("PROCESSING");
        record.setCreatedAt(now);
        record.setExpiredAt(now.plusHours(24));

        try {
            mapper.insert(record);
        } catch (DuplicateKeyException dup) {
            SysIdempotencyKey existing = mapper.selectOne(new LambdaQueryWrapper<SysIdempotencyKey>()
                    .eq(SysIdempotencyKey::getBookId, ctx.bookId())
                    .eq(SysIdempotencyKey::getIdemKey, idemKey)
                    .eq(SysIdempotencyKey::getBizAction, bizAction));
            if (existing != null && "SUCCEEDED".equals(existing.getStatus()) && existing.getResponseJson() != null) {
                return objectMapper.readValue(existing.getResponseJson(), responseType);
            }
            throw new BizException(ErrorCode.ERR_IDEMPOTENCY_CONFLICT);
        }

        T result = action.get();
        record.setStatus("SUCCEEDED");
        record.setResponseJson(objectMapper.writeValueAsString(result));
        mapper.updateById(record);
        return result;
    }
}
