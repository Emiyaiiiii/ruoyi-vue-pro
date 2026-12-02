package cn.iocoder.yudao.module.review.controller.admin.record.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 智能审查记录分页查询
 *
 * @author 吴皓
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ReviewRecordPageReqVO extends PageParam {

    /** 审查类型：bid / price / contract */
    private String type;

    /** 状态：QUEUED / RUNNING / DONE / FAILED */
    private String status;

    /** 项目名称（模糊） */
    private String project;
}
