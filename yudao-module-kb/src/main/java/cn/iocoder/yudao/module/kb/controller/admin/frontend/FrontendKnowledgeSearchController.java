package cn.iocoder.yudao.module.kb.controller.admin.frontend;

import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.kb.controller.admin.frontend.vo.FrontendKbSearchReqVO;
import cn.iocoder.yudao.module.kb.controller.admin.frontend.vo.FrontendResult;
import cn.iocoder.yudao.module.kb.dal.dataobject.library.LibraryDO;
import cn.iocoder.yudao.module.kb.dal.mysql.library.LibraryMapper;
import cn.iocoder.yudao.module.kb.framework.config.VectorTaskConfig;
import cn.iocoder.yudao.module.kb.service.library.LibraryService;
import cn.iocoder.yudao.module.kb.service.library.rule.VisibilityContext;
import cn.iocoder.yudao.module.kb.service.library.rule.VisibilityRuleEngine;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 前端 C 端 - 知识检索兼容层
 *
 * <p>前端 {@code KBSearchPanel.vue}/{@code KBSearchDialog.vue} 调用
 * {@code POST /knowledge-bases/{kbId}/search}，Java 侧此前未实现。这里补充兼容接口，
 * 内部转发 python-vector 的 {@code POST /api/v1/search}，返回前端约定的扁平结构：
 * <pre>
 * { results: [ { content, fileName, similarity, semanticScore, keywordScore, finalScore, metadata } ] }
 * </pre>
 *
 * <p>权限：单库检索按「项目成果库仅项目成员可打开」校验；多库检索对每个库逐一校验。
 *
 * @author 吴皓
 */
@Tag(name = "前端 C 端 - 知识检索兼容层")
@RestController
@Slf4j
public class FrontendKnowledgeSearchController {

    private static final int DEFAULT_TOP_K = 10;
    private static final int READ_TIMEOUT_MS = 60000;

    @Resource
    private VectorTaskConfig vectorTaskConfig;

    @Resource
    private LibraryMapper libraryMapper;

    @Resource
    private VisibilityRuleEngine visibilityRuleEngine;

    @Resource
    private LibraryService libraryService;

    private RestTemplate restTemplate;

    @PostConstruct
    void initRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(vectorTaskConfig.getConnectTimeoutMs());
        factory.setReadTimeout(READ_TIMEOUT_MS);
        this.restTemplate = new RestTemplate(factory);
    }

    /**
     * 单库检索（前端搜索面板现用路径）
     */
    @PostMapping({"/knowledge-bases/{kbId}/search", "/knowledge-bases/{kbId}/search/"})
    @Operation(summary = "前端单库知识检索")
    public FrontendResult<Map<String, Object>> search(@PathVariable("kbId") Long kbId,
                                                      @RequestBody(required = false) FrontendKbSearchReqVO req) {
        if (kbId == null) {
            return FrontendResult.error("知识库 ID 不能为空");
        }
        String denied = checkCanView(kbId);
        if (denied != null) {
            return FrontendResult.error(denied);
        }
        return doSearch(req, Collections.singletonList(kbId));
    }

    /**
     * 多库检索（知识搜索页「全部知识库/指定库」使用）
     */
    @PostMapping({"/knowledge-bases/search", "/knowledge-bases/search/"})
    @Operation(summary = "前端多库知识检索")
    public FrontendResult<Map<String, Object>> searchMulti(@RequestBody(required = false) FrontendKbSearchReqVO req) {
        List<Long> kbIds = req != null ? req.getKbIds() : null;
        if (kbIds == null || kbIds.isEmpty()) {
            // 「全部知识库」：解析当前用户可见的全部知识库；python-vector 在缺少 ids 时会直接返回空
            kbIds = resolveVisibleKbIds();
        } else {
            for (Long kbId : kbIds) {
                String denied = checkCanView(kbId);
                if (denied != null) {
                    return FrontendResult.error(denied);
                }
            }
        }
        return doSearch(req, kbIds);
    }

    /** 当前用户可见的知识库 ID 列表（公开 / 自建 / 关注 / 部门共享 / 项目成员） */
    private List<Long> resolveVisibleKbIds() {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        VisibilityContext ctx = visibilityRuleEngine.buildContext(userId);
        List<LibraryDO> visible = visibilityRuleEngine.filterVisible(ctx, libraryMapper.selectList());
        List<Long> ids = new ArrayList<>();
        for (LibraryDO lib : visible) {
            ids.add(lib.getId());
        }
        return ids;
    }

    // ---------- 内部逻辑 ----------

    private FrontendResult<Map<String, Object>> doSearch(FrontendKbSearchReqVO req, List<Long> kbIds) {
        String query = req != null ? req.getQuery() : null;
        if (query == null || query.trim().isEmpty()) {
            return FrontendResult.error("检索内容不能为空");
        }
        Integer topK = req.getTopK() != null && req.getTopK() > 0 ? req.getTopK() : DEFAULT_TOP_K;
        String searchType = req.getSearchType() != null && !req.getSearchType().isEmpty()
                ? req.getSearchType() : "unified";

        Map<String, Object> payload = new HashMap<>();
        payload.put("query", query.trim());
        if (kbIds != null && !kbIds.isEmpty()) {
            payload.put("knowledge_base_ids", kbIds);
        }
        payload.put("source_type", "document");
        payload.put("search_type", searchType);
        payload.put("top_k", topK);
        payload.put("return_formatted", false);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null) {
            headers.set("X-Tenant-Id", String.valueOf(tenantId));
        }

        String url = vectorTaskConfig.getPythonServiceUrl() + "/api/v1/search";
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> resp = restTemplate.postForObject(
                    url, new HttpEntity<>(payload, headers), Map.class);
            return FrontendResult.ok(buildResult(resp, query));
        } catch (RestClientException e) {
            log.warn("[kb-search] 调用 python 检索服务失败 url={} err={}", url, e.getMessage());
            return FrontendResult.error("知识检索服务不可用，请确认向量服务已启动");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> buildResult(Map<String, Object> resp, String query) {
        Map<String, Object> data = resp != null && resp.get("data") instanceof Map
                ? (Map<String, Object>) resp.get("data") : Collections.emptyMap();
        List<Map<String, Object>> rawResults = data.get("results") instanceof List
                ? (List<Map<String, Object>>) data.get("results") : Collections.emptyList();

        List<Map<String, Object>> results = new ArrayList<>(rawResults.size());
        for (Map<String, Object> raw : rawResults) {
            Map<String, Object> metadata = raw.get("metadata") instanceof Map
                    ? (Map<String, Object>) raw.get("metadata") : Collections.emptyMap();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("content", raw.get("content"));
            item.put("metadata", metadata);

            Object title = metadata.get("document_title");
            if (title == null || String.valueOf(title).trim().isEmpty()) {
                title = raw.get("title");
            }
            item.put("fileName", title);

            Object score = raw.get("score");
            item.put("finalScore", score);
            Object vectorScore = metadata.get("vector_score");
            Object keywordScore = metadata.get("keyword_score");
            if (vectorScore instanceof Number && keywordScore instanceof Number) {
                item.put("semanticScore", vectorScore);
                item.put("keywordScore", keywordScore);
            }
            item.put("similarity", vectorScore instanceof Number ? vectorScore : score);
            results.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("query", query);
        result.put("total", results.size());
        result.put("results", results);
        result.put("statistics", data.get("statistics"));
        return result;
    }

    @SuppressWarnings("unchecked")
    private String checkCanView(Long kbId) {
        LibraryDO lib = libraryMapper.selectById(kbId);
        if (lib != null && lib.getIsProject() != null && lib.getIsProject() == 1
                && !libraryService.canOpenProjectLibrary(kbId)) {
            return "无权限打开该知识库（仅项目成员可访问）";
        }
        return null;
    }
}
