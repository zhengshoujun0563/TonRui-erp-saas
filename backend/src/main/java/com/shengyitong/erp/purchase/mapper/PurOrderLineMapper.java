package com.shengyitong.erp.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.purchase.entity.PurOrderLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PurOrderLineMapper extends BaseMapper<PurOrderLine> {

    @Select("SELECT * FROM pur_order_line WHERE id = #{id} AND book_id = #{bookId} FOR UPDATE")
    PurOrderLine selectForUpdate(@Param("id") Long id, @Param("bookId") Long bookId);
}
