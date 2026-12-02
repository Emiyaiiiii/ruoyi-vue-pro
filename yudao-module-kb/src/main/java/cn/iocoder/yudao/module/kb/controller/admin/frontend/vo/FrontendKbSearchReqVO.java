package cn.iocoder.yudao.module.kb.controller.admin.frontend.vo;

import lombok.Data;

import java.util.List;

/**
 * 前端 C 端 - 知识检索入参
 *
 * <p>单库检索使用 {@code /knowledge-bases/{kbId}/search}，此时 kbId 以外参数可只传 query/topK；
 * 多库检索使用 {@code /knowledge-bases/search}，需传 kbIds。
 *
 * @author 吴皓
 */
@Data
public class FrontendKbSearchReqVO {

    /** 检索查询文本 */
    private String query;

    /** 返回条数，默认 10 */
    private Integer topK;

    /** 限定单个文档（预留，Python 检索接口暂未开放该过滤） */
    private Long filterFileId;

    /** 多库检索时的知识库 ID 列表 */
    private List<Long> kbIds;

    /** 检索类型：unified / hybrid / vector / keyword，默认 unified */
    private String searchType;
}
