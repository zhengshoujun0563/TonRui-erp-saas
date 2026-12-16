package com.shengyitong.erp.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.purchase.entity.PurOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PurOrderMapper extends BaseMapper<PurOrder> {

    @Select("SELECT * FROM pur_order WHERE tenant_id = #{tenantId} AND book_id = #{bookId} AND id = #{id} FOR UPDATE")
    PurOrder selectForUpdate(@Param("tenantId") Long tenantId, @Param("bookId") Long bookId, @Param("id") Long id);
}
