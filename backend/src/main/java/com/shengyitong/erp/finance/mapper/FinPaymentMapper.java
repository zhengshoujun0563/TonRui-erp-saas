package com.shengyitong.erp.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.finance.entity.FinPayment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FinPaymentMapper extends BaseMapper<FinPayment> {

    @Select("SELECT * FROM fin_payment WHERE tenant_id = #{tenantId} AND book_id = #{bookId} AND id = #{id} FOR UPDATE")
    FinPayment selectForUpdate(@Param("tenantId") Long tenantId, @Param("bookId") Long bookId, @Param("id") Long id);
}
