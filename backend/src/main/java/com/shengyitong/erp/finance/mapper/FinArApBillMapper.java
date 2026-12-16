package com.shengyitong.erp.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.finance.entity.FinArApBill;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FinArApBillMapper extends BaseMapper<FinArApBill> {

    @Select("SELECT * FROM fin_ar_ap_bill WHERE id = #{id} AND book_id = #{bookId} FOR UPDATE")
    FinArApBill selectForUpdate(@Param("id") Long id, @Param("bookId") Long bookId);
}
