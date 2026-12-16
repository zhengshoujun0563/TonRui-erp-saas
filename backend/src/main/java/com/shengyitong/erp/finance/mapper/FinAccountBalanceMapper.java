package com.shengyitong.erp.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.finance.entity.FinAccountBalance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FinAccountBalanceMapper extends BaseMapper<FinAccountBalance> {

    @Select("SELECT * FROM fin_account_balance WHERE tenant_id = #{tenantId} AND book_id = #{bookId} AND account_id = #{accountId} FOR UPDATE")
    FinAccountBalance selectForUpdate(@Param("tenantId") Long tenantId,
                                      @Param("bookId") Long bookId,
                                      @Param("accountId") Long accountId);
}
