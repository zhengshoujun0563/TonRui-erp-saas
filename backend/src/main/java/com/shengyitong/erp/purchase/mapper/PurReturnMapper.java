package com.shengyitong.erp.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.purchase.entity.PurReturn;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PurReturnMapper extends BaseMapper<PurReturn> {

    @Select("SELECT * FROM pur_return WHERE tenant_id = #{tenantId} AND book_id = #{bookId} AND id = #{id} FOR UPDATE")
    PurReturn selectForUpdate(@Param("tenantId") Long tenantId, @Param("bookId") Long bookId, @Param("id") Long id);
}
