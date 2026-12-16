package com.shengyitong.erp.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.purchase.entity.PurReceiptLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PurReceiptLineMapper extends BaseMapper<PurReceiptLine> {

    @Select("SELECT * FROM pur_receipt_line WHERE id = #{id} AND book_id = #{bookId} FOR UPDATE")
    PurReceiptLine selectForUpdate(@Param("id") Long id, @Param("bookId") Long bookId);
}
