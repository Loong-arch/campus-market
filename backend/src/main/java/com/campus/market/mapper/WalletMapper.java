package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.entity.Wallet;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 钱包 Mapper
 * 自定义原子 SQL 保证金额操作并发安全（余额不足时条件不成立，返回0行）
 */
public interface WalletMapper extends BaseMapper<Wallet> {

    /**
     * 扣减余额（消费/退款扣款）
     * 条件 balance >= amount 保证不会扣成负数，防止并发超扣
     * @return 受影响行数，0 表示余额不足
     */
    @Update("UPDATE wallet SET balance = balance - #{amount} WHERE owner_type = #{ownerType} AND owner_id = #{ownerId} AND balance >= #{amount}")
    int deductBalance(@Param("ownerType") Integer ownerType,
                      @Param("ownerId") Long ownerId,
                      @Param("amount") BigDecimal amount);

    /**
     * 增加余额（充值/结算收入/退款）
     */
    @Update("UPDATE wallet SET balance = balance + #{amount} WHERE owner_type = #{ownerType} AND owner_id = #{ownerId}")
    int addBalance(@Param("ownerType") Integer ownerType,
                   @Param("ownerId") Long ownerId,
                   @Param("amount") BigDecimal amount);

    /**
     * 扣减积分（下单抵扣）
     * 条件 points >= #{points} 保证积分不为负
     */
    @Update("UPDATE wallet SET points = points - #{points} WHERE owner_type = #{ownerType} AND owner_id = #{ownerId} AND points >= #{points}")
    int deductPoints(@Param("ownerType") Integer ownerType,
                     @Param("ownerId") Long ownerId,
                     @Param("points") Integer points);

    /**
     * 锁定钱包行（当前读），用于充值时的幂等判断与单日限额判断串行化
     */
    @Select("SELECT * FROM wallet WHERE owner_type = #{ownerType} AND owner_id = #{ownerId} FOR UPDATE")
    Wallet selectForUpdate(@Param("ownerType") Integer ownerType,
                           @Param("ownerId") Long ownerId);

    /**
     * 增加积分（消费获得积分）
     */
    @Update("UPDATE wallet SET points = points + #{points} WHERE owner_type = #{ownerType} AND owner_id = #{ownerId}")
    int addPoints(@Param("ownerType") Integer ownerType,
                  @Param("ownerId") Long ownerId,
                  @Param("points") Integer points);
}
