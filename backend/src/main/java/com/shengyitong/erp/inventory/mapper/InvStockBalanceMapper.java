package com.shengyitong.erp.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.inventory.entity.InvStockBalance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InvStockBalanceMapper extends BaseMapper<InvStockBalance> {

    @Select("SELECT * FROM inv_stock_balance WHERE tenant_id = #{tenantId} AND book_id = #{bookId} AND warehouse_id = #{warehouseId} AND sku_id = #{skuId} FOR UPDATE")
    InvStockBalance selectForUpdate(@Param("tenantId") Long tenantId,
                                    @Param("bookId") Long bookId,
                                    @Param("warehouseId") Long warehouseId,
                                    @Param("skuId") Long skuId);
}
