package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.entity.ReturnRequest;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 退货申请 Mapper
 */
public interface ReturnRequestMapper extends BaseMapper<ReturnRequest> {

    /**
     * 原子审核退货申请：仅「待审核(0)」可迁移，防止并发/重复审核造成重复退款
     *
     * @return 受影响行数，0 表示已处理
     */
    @Update("UPDATE return_request SET status = #{status}, audit_time = #{auditTime}, " +
            "audit_by = #{auditBy}, audit_remark = #{remark}, update_time = NOW() " +
            "WHERE id = #{id} AND status = 0")
    int audit(@Param("id") Long id,
              @Param("status") Integer status,
              @Param("auditTime") LocalDateTime auditTime,
              @Param("auditBy") Long auditBy,
              @Param("remark") String remark);
}
