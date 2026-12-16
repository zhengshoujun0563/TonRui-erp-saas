package com.shengyitong.erp.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.purchase.entity.PurReceipt;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PurReceiptMapper extends BaseMapper<PurReceipt> {

    @Select("SELECT * FROM pur_receipt WHERE tenant_id = #{tenantId} AND book_id = #{bookId} AND id = #{id} FOR UPDATE")
    PurReceipt selectForUpdate(@Param("tenantId") Long tenantId, @Param("bookId") Long bookId, @Param("id") Long id);
}
