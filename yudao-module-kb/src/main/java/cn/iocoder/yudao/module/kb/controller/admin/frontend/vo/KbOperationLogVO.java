package cn.iocoder.yudao.module.kb.controller.admin.frontend.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * 前端 C 端 - 知识库操作日志 VO（snake_case）
 *
 * @author 吴皓
 */
@Data
public class KbOperationLogVO {

    private Long id;

    @JsonProperty("kb_id")
    private Long kbId;

    @JsonProperty("kb_name")
    private String kbName;

    /** 操作类型编码：create/update/delete/upload/delete_file/rename_file/move_file/share/public */
    private String operation;

    /** 操作类型中文名 */
    @JsonProperty("operation_label")
    private String operationLabel;

    /** 操作对象 */
    private String target;

    @JsonProperty("user_id")
    private Long userId;

    @JsonProperty("user_name")
    private String userName;

    private String ip;

    /** 结果：0=成功，1=失败 */
    private Integer result;

    @JsonProperty("result_label")
    private String resultLabel;

    private String detail;

    @JsonProperty("create_time")
    private String createTime;

}
