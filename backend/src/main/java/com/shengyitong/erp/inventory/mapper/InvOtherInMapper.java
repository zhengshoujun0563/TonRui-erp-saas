package com.shengyitong.erp.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.inventory.entity.InvOtherIn;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InvOtherInMapper extends BaseMapper<InvOtherIn> {

    @Select("SELECT * FROM inv_other_in WHERE tenant_id = #{tenantId} AND book_id = #{bookId} AND id = #{id} AND deleted_at IS NULL FOR UPDATE")
    InvOtherIn selectForUpdate(@Param("tenantId") Long tenantId,
                               @Param("bookId") Long bookId,
                               @Param("id") Long id);
}
