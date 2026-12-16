package com.shengyitong.erp.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.finance.entity.FinPartnerBalance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FinPartnerBalanceMapper extends BaseMapper<FinPartnerBalance> {

    @Select("SELECT * FROM fin_partner_balance WHERE tenant_id = #{tenantId} AND book_id = #{bookId} AND partner_id = #{partnerId} FOR UPDATE")
    FinPartnerBalance selectForUpdate(@Param("tenantId") Long tenantId,
                                      @Param("bookId") Long bookId,
                                      @Param("partnerId") Long partnerId);
}
