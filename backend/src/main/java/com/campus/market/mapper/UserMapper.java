package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.entity.User;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 普通用户 Mapper
 */
public interface UserMapper extends BaseMapper<User> {

    /**
     * 行锁查询用户：拉黑/解除在事务内串行执行，避免并发产生重复生效记录
     */
    @Select("SELECT * FROM user WHERE id = #{id} FOR UPDATE")
    User selectByIdForUpdate(@Param("id") Long id);

    /**
     * 注销用户：逻辑删除 + 匿名化（保留 id 供订单/评价等历史数据追溯）
     */
    @Update("UPDATE user SET username = #{username}, password = #{password}, name = #{name}, phone = #{phone}, " +
            "email = #{email}, city = #{city}, bank_account = #{bankAccount}, avatar = #{avatar}, " +
            "deleted = 1, delete_time = #{deleteTime}, delete_operator = #{deleteOperator}, " +
            "delete_reason = #{deleteReason} WHERE id = #{id} AND deleted = 0")
    int anonymize(User user);
}
