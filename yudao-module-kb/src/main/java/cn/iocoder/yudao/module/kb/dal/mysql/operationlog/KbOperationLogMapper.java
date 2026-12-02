package cn.iocoder.yudao.module.kb.dal.mysql.operationlog;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.kb.dal.dataobject.operationlog.KbOperationLogDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 知识库操作日志 Mapper
 *
 * @author 吴皓
 */
@Mapper
public interface KbOperationLogMapper extends BaseMapperX<KbOperationLogDO> {

    default PageResult<KbOperationLogDO> selectPage(PageParam pageParam, Long kbId, String operation, String search) {
        return selectPage(pageParam, new LambdaQueryWrapperX<KbOperationLogDO>()
                .eqIfPresent(KbOperationLogDO::getKbId, kbId)
                .eqIfPresent(KbOperationLogDO::getOperation, operation)
                .likeIfPresent(KbOperationLogDO::getKbName, search)
                .orderByDesc(KbOperationLogDO::getCreateTime)
                .orderByDesc(KbOperationLogDO::getId));
    }

}
