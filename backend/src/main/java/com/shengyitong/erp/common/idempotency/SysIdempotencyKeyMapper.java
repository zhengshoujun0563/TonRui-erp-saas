package com.shengyitong.erp.common.idempotency;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SysIdempotencyKeyMapper extends BaseMapper<SysIdempotencyKey> {
}
