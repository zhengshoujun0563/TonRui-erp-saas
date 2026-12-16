package com.shengyitong.erp.system.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.system.entity.SysCodeSequence;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface SysCodeSequenceMapper extends BaseMapper<SysCodeSequence> {

    @InterceptorIgnore(tenantLine = "true")
    @Insert("INSERT INTO sys_code_sequence (id, tenant_id, book_id, rule_code, period_key, current_val, updated_at) " +
            "VALUES (#{id}, #{tenantId}, #{bookId}, #{ruleCode}, #{periodKey}, LAST_INSERT_ID(#{seqStart}), #{updatedAt}) " +
            "ON DUPLICATE KEY UPDATE current_val = LAST_INSERT_ID(current_val + 1), updated_at = #{updatedAt}")
    int upsertAndIncrement(@Param("id") Long id,
                           @Param("tenantId") Long tenantId,
                           @Param("bookId") Long bookId,
                           @Param("ruleCode") String ruleCode,
                           @Param("periodKey") String periodKey,
                           @Param("seqStart") long seqStart,
                           @Param("updatedAt") LocalDateTime updatedAt);

    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT LAST_INSERT_ID()")
    Long selectLastInsertId();
}
