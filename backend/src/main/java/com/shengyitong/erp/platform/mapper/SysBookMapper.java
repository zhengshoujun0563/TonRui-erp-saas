package com.shengyitong.erp.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengyitong.erp.platform.entity.SysBook;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Mapper
public interface SysBookMapper extends BaseMapper<SysBook> {

    /**
     * 原子抢占启用：仅当当前不是 ENABLED 时更新一行。并发第二个请求得到 0 行并中止过账。
     */
    @Update("""
            UPDATE sys_book
               SET init_status = 'ENABLED',
                   init_cutoff_date = #{cutoff},
                   book_start_date = #{bookStart},
                   locked_until_date = #{cutoff},
                   enabled_at = #{now},
                   enabled_by = #{memberId},
                   updated_by = #{memberId},
                   updated_at = #{now},
                   version = version + 1
             WHERE id = #{id}
               AND tenant_id = #{tenantId}
               AND init_status <> 'ENABLED'
            """)
    int casMarkEnabled(@Param("id") Long id,
                       @Param("tenantId") Long tenantId,
                       @Param("cutoff") LocalDate cutoff,
                       @Param("bookStart") LocalDate bookStart,
                       @Param("now") LocalDateTime now,
                       @Param("memberId") Long memberId);
}
