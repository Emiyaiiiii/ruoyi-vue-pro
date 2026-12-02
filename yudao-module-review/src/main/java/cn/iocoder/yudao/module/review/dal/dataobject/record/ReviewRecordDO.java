package cn.iocoder.yudao.module.review.dal.dataobject.record;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * 智能审查记录
 *
 * <p>轻量留存：主表保存任务摘要与侧车返回的完整任务 JSON（task_json），
 * 便于列表展示与详情回显，避免在 Java 侧重复拆分 findings/metrics 表。
 *
 * @author 吴皓
 */
@TableName("review_record")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewRecordDO extends TenantBaseDO {

    @TableId
    private Long id;

    /** 侧车任务 ID（smart-review-poc /api/tasks 返回的 id） */
    private String taskId;

    /** 审查类型：bid / price / contract */
    private String type;

    /** 项目名称 */
    private String project;

    /** 标段名称 */
    private String sectionName;

    /** 单位名称 */
    private String company;

    /** 招标方式 */
    private String bidMethod;

    /** 分类 */
    private String category;

    /** 任务类型 */
    private String taskType;

    /** 状态：QUEUED / RUNNING / DONE / FAILED */
    private String status;

    /** 进度 0-100 */
    private Integer progress;

    /** 实际执行的引擎：RULE / DSH / DIRECT_API */
    private String engine;

    /** 失败原因 */
    private String error;

    /** 上传文件名（JSON 数组字符串） */
    private String fileNames;

    /** 侧车返回的完整任务 JSON */
    private String taskJson;
}
