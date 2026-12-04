package cn.iocoder.yudao.module.kb.dal.dataobject.levelconfig;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;

/**
 * 知识库层级配置 DO
 *
 * <p>层级配置是跨租户共用的基础数据（level_code 全局唯一，各租户分类统一引用同一份配置），
 * 因此标记 {@link TenantIgnore} 不参与多租户过滤，否则新租户查不到配置会导致
 * 可见性规则为空、私有知识库无法在分类列表展示。
 *
 * @author 吴皓
 */
@TenantIgnore
@TableName("kb_level_config")
@KeySequence("kb_level_config_seq") // 用于 Oracle、PostgreSQL、Kingbase、DB2、H2 数据库的主键自增。如果是 MySQL 等数据库，可不写。
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LevelConfigDO extends BaseDO {

    /**
     * 主键ID
     */
    @TableId
    private Long id;
    /**
     * 层级编码
     */
    private String levelCode;
    /**
     * 层级名称
     */
    private String levelName;
    /**
     * 可见规则: 1=按所有者, 2=按归属部门, 3=全员, 5=指定部门列表
     */
    private Integer visibilityRule;
    /**
     * 归属维度: 0=无, 1=用户, 2=部门
     */
    private Integer ownerDim;
    /**
     * 分类可见部门范围: NULL=全员可见, JSON数组[101,102]=仅指定部门
     */
    private String deptScope;
    /**
     * 排序
     */
    private Integer sort;
    /**
     * 状态: 0=启用, 1=禁用
     */
    private Integer status;


}