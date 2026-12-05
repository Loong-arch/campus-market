package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.entity.Merchant;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 商家 Mapper
 */
public interface MerchantMapper extends BaseMapper<Merchant> {

    /**
     * 行锁查询商家：处罚/解除在事务内串行执行，避免并发重复叠加或重复下架
     */
    @Select("SELECT * FROM merchant WHERE id = #{id} FOR UPDATE")
    Merchant selectByIdForUpdate(@Param("id") Long id);
}
