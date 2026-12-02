package cn.iocoder.yudao.module.review.dal.mysql.record;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.review.dal.dataobject.record.ReviewRecordDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 智能审查记录 Mapper
 *
 * @author 吴皓
 */
@Mapper
public interface ReviewRecordMapper extends BaseMapperX<ReviewRecordDO> {
}
