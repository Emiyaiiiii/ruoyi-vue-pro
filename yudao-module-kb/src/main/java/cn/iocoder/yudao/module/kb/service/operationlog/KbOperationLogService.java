package cn.iocoder.yudao.module.kb.service.operationlog;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.module.kb.dal.dataobject.library.LibraryDO;
import cn.iocoder.yudao.module.kb.dal.dataobject.operationlog.KbOperationLogDO;
import cn.iocoder.yudao.module.kb.dal.mysql.library.LibraryMapper;
import cn.iocoder.yudao.module.kb.dal.mysql.operationlog.KbOperationLogMapper;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import cn.iocoder.yudao.module.system.api.user.dto.AdminUserRespDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 知识库操作日志 Service
 *
 * <p>提供日志写入（入库/删除/授权等动作埋点）与分页查询。
 * 写入失败只记录告警，不影响主流程。
 *
 * @author 吴皓
 */
@Slf4j
@Service
public class KbOperationLogService {

    @Resource
    private KbOperationLogMapper operationLogMapper;

    @Resource
    private LibraryMapper libraryMapper;

    @Resource
    private AdminUserApi adminUserApi;

    /**
     * 记录操作日志（自动补全知识库名称）
     */
    public void record(Long kbId, String operation, String target, boolean success, String detail) {
        record(kbId, null, operation, target, success, detail);
    }

    /**
     * 记录操作日志。
     *
     * @param kbId      知识库 ID
     * @param kbName    知识库名称（知识库删除场景需在删除前取好并传入，为空则按 ID 查询）
     * @param operation 操作类型
     * @param target    操作对象
     * @param success   是否成功
     * @param detail    备注
     */
    public void record(Long kbId, String kbName, String operation, String target, boolean success, String detail) {
        try {
            KbOperationLogDO logDO = new KbOperationLogDO();
            logDO.setKbId(kbId);
            logDO.setKbName(truncate(kbName != null ? kbName : resolveKbName(kbId), 250));
            logDO.setOperation(operation);
            logDO.setTarget(truncate(target, 500));
            Long userId = SecurityFrameworkUtils.getLoginUserId();
            logDO.setUserId(userId);
            logDO.setUserName(truncate(resolveUserName(userId), 120));
            logDO.setIp(truncate(resolveIp(), 60));
            logDO.setResult(success ? 0 : 1);
            logDO.setDetail(truncate(detail, 900));
            operationLogMapper.insert(logDO);
        } catch (Exception ex) {
            log.warn("[record][kbId({}) operation({}) 记录操作日志失败]", kbId, operation, ex);
        }
    }

    /**
     * 分页查询操作日志（按知识库、操作类型、知识库名称过滤）
     */
    public PageResult<KbOperationLogDO> getPage(Long kbId, String operation, String search,
                                                Integer pageNo, Integer pageSize) {
        PageParam pageParam = new PageParam();
        pageParam.setPageNo(pageNo == null || pageNo < 1 ? 1 : pageNo);
        pageParam.setPageSize(pageSize == null || pageSize < 1 ? 10 : pageSize);
        return operationLogMapper.selectPage(pageParam, kbId, operation, search);
    }

    private String resolveKbName(Long kbId) {
        if (kbId == null) {
            return "";
        }
        try {
            LibraryDO lib = libraryMapper.selectById(kbId);
            return lib != null ? lib.getName() : "";
        } catch (Exception ex) {
            return "";
        }
    }

    private String resolveUserName(Long userId) {
        if (userId == null) {
            return "系统";
        }
        try {
            AdminUserRespDTO user = adminUserApi.getUser(userId);
            if (user == null || user.getNickname() == null) {
                return String.valueOf(userId);
            }
            return user.getNickname();
        } catch (Exception ex) {
            return String.valueOf(userId);
        }
    }

    private String resolveIp() {
        try {
            return ServletUtils.getClientIP();
        } catch (Exception ex) {
            return "";
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

}
