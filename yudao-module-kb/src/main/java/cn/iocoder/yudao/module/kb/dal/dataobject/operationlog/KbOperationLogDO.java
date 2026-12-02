package cn.iocoder.yudao.module.kb.dal.dataobject.operationlog;

import lombok.*;
import com.baomidou.mybatisplus.annotation.*;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;

/**
 * 知识库操作日志 DO
 *
 * <p>记录知识库维度的关键动作（入库/删除/授权等），用于管理端与权限详情页展示。
 *
 * @author 吴皓
 */
@TableName("kb_operation_log")
@KeySequence("kb_operation_log_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KbOperationLogDO extends BaseDO {

    /**
     * 主键ID
     */
    @TableId
    private Long id;
    /**
     * 知识库ID
     */
    private Long kbId;
    /**
     * 知识库名称（冗余，知识库删除后仍可追溯）
     */
    private String kbName;
    /**
     * 操作类型：create/update/delete/upload/delete_file/rename_file/move_file/share/public
     */
    private String operation;
    /**
     * 操作对象（文件名/部门/知识库名等）
     */
    private String target;
    /**
     * 操作人ID
     */
    private Long userId;
    /**
     * 操作人姓名
     */
    private String userName;
    /**
     * 客户端IP
     */
    private String ip;
    /**
     * 结果：0=成功，1=失败
     */
    private Integer result;
    /**
     * 备注/详情
     */
    private String detail;

}
