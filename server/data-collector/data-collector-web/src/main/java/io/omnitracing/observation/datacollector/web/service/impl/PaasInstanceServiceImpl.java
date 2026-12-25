package io.omnitracing.observation.datacollector.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Value;
import javax.annotation.PostConstruct;
import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.datacollector.dto.RegionDTO;
import io.omnitracing.observation.datacollector.dto.TencentPaasInstanceDTO;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceAddReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstancePageReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceSaveOrUpdateReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceUpdateReq;
import io.omnitracing.observation.datacollector.dto.req.RelationSvrPaasSaveReq;
import io.omnitracing.observation.datacollector.dto.req.TencentInstancePageReq;
import io.omnitracing.observation.datacollector.enums.ConfigStatusEnum;
import io.omnitracing.observation.datacollector.enums.PaasTypeEnum;
import io.omnitracing.observation.datacollector.web.config.CollectorConfig;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.CdbInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.CkafkaInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.EsInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.EtcdInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.PgsqlInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.RedisInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.TdsqlInstancesReq;
import io.omnitracing.observation.datacollector.web.mapper.PaasInstanceMapper;
import io.omnitracing.observation.datacollector.web.model.PaasAppKeyPO;
import io.omnitracing.observation.datacollector.web.model.PaasInstancePO;
import io.omnitracing.observation.datacollector.web.model.PaasInstanceTypePO;
import io.omnitracing.observation.datacollector.web.service.PaasAppKeyService;
import io.omnitracing.observation.datacollector.web.service.PaasInstanceService;
import io.omnitracing.observation.datacollector.web.service.RelationSvrPaasService;
import io.omnitracing.observation.datacollector.web.service.TencentcloudService;
import io.omnitracing.observation.datacollector.web.util.AssertUtils;
import com.tencentcloudapi.cdb.v20170320.models.DescribeDBInstancesResponse;
import com.tencentcloudapi.cdb.v20170320.models.InstanceInfo;
import com.tencentcloudapi.cetcd.v20220325.models.DescribeEtcdInstancesResponse;
import com.tencentcloudapi.cetcd.v20220325.models.Etcd;
import com.tencentcloudapi.ckafka.v20190819.models.DescribeInstancesDetailResponse;
import com.tencentcloudapi.ckafka.v20190819.models.InstanceDetailResponse;
import com.tencentcloudapi.dcdb.v20180411.models.DCDBInstanceInfo;
import com.tencentcloudapi.dcdb.v20180411.models.DescribeDCDBInstancesResponse;
import com.tencentcloudapi.postgres.v20170312.models.DBInstance;
import com.tencentcloudapi.postgres.v20170312.models.DBInstanceNetInfo;
import com.tencentcloudapi.redis.v20180412.models.DescribeInstancesResponse;
import com.tencentcloudapi.redis.v20180412.models.InstanceSet;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class PaasInstanceServiceImpl extends ServiceImpl<PaasInstanceMapper, PaasInstancePO> implements PaasInstanceService {

    /**
     * region列表 JSON
     */
    @Value("${paas.instance.region:[]}")
    private String regionJson;

    private List<RegionDTO> regionList;

    @PostConstruct
    public void initRegions() {
        if (StringUtils.isNotBlank(regionJson)) {
            try {
                this.regionList = JsonUtils.toList(regionJson, RegionDTO.class);
            } catch (Exception e) {
                this.regionList = new ArrayList<>();
            }
        } else {
            this.regionList = new ArrayList<>();
        }
    }

    @Autowired
    private TencentcloudService tencentcloudService;

    @Autowired
    private RelationSvrPaasService relationSvrPaasService;

    @Autowired
    private PaasAppKeyService paasAppKeyService;

    @Autowired
    private CollectorConfig collectorConfig;


    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<PaasInstancePO> insert(PaasInstanceAddReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        AssertUtils.isNotNull(req.getGroupId(), "业务组ID不能为空");
        AssertUtils.isNotNull(req.getSecretId(), "秘钥ID不能为空");
        AssertUtils.isNotNull(req.getSecretKey(), "密钥不能为空");
        // 获取实例列表
        List<PaasInstanceAddReq.InstanceInfo> instances = req.getInstances();
        AssertUtils.isNotEmpty(instances, "实例列表不能为空");
        List<String> instanceIds = instances.stream().map(PaasInstanceAddReq.InstanceInfo::getInstanceId).collect(Collectors.toList());
        AssertUtils.isNotEmpty(instanceIds, "实例列表不能为空");
        String env = req.getEnv();
        AssertUtils.isNotBlank(env, "环境不能为空");
        List<PaasInstancePO> insertList;
        // 查询腾讯云实例信息
        TencentInstancePageReq tencentInstanceReq = new TencentInstancePageReq();
        BeanUtils.copyProperties(req, tencentInstanceReq);
        tencentInstanceReq.setPageSize(instanceIds.size());
        tencentInstanceReq.setSecretId(req.getSecretId());
        tencentInstanceReq.setSecretKey(req.getSecretKey());
        tencentInstanceReq.setRegion(req.getRegion());
        tencentInstanceReq.setInstanceIds(instanceIds);
        Page<TencentPaasInstanceDTO> page = this.queryTencentInstance(tencentInstanceReq);
        AssertUtils.isNotEmpty(page.getRecords(), "获取实例信息失败");
        Map<String, TencentPaasInstanceDTO> instanceMap = page.getRecords().stream().collect(Collectors.toMap(TencentPaasInstanceDTO::getInstanceId, o -> o));
        insertList = instanceIds.stream()
                .map(instanceId -> {
                    TencentPaasInstanceDTO tencentPaasInstance = instanceMap.get(instanceId);
                    AssertUtils.isNotNull(tencentPaasInstance, "获取实例信息失败,instanceId=" + instanceId);
                    PaasInstancePO insert = new PaasInstancePO();
                    // 属性复制
                    BeanUtils.copyProperties(req, insert);
                    insert.setRegion(tencentPaasInstance.getRegion());
                    String instanceName = tencentPaasInstance.getInstanceName();
                    insert.setName(StringUtils.isBlank(instanceName) ? instanceId : instanceName);
                    insert.setIp(tencentPaasInstance.getIp());
                    insert.setPort(tencentPaasInstance.getPort());
                    insert.setInstanceId(instanceId);
                    insert.setStatus(ConfigStatusEnum.ENABLED.getCode());
                    insert.setCreateBy(req.getCreateBy());
                    insert.setExtraData(tencentPaasInstance.getExtraData());
                    return insert;
                })
                .collect(Collectors.toList());
        // save
        boolean save = this.saveBatch(insertList);
        AssertUtils.isTrue(save, "新增失败");
        // 关联服务
        for (PaasInstanceAddReq.InstanceInfo instance : instances) {
            List<String> services = instance.getServices();
            if (CollectionUtils.isEmpty(services)) {
                continue;
            }
            RelationSvrPaasSaveReq relationReq = new RelationSvrPaasSaveReq()
                    .setServices(services)
                    .setInstanceId(instance.getInstanceId())
                    .setEnv(env)
                    .setGroupId(req.getGroupId())
                    .setCreateBy(req.getCreateBy());
            relationSvrPaasService.save(relationReq);
        }
        return insertList;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaasInstancePO update(PaasInstanceUpdateReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        AssertUtils.isNotNull(req.getId(), "id不能为空");
        // 判断是否存在
        PaasInstancePO exist = this.getById(req.getId());
        AssertUtils.isNotNull(exist, "信息不存在");
        // update
        PaasInstancePO update = new PaasInstancePO();
        BeanUtils.copyProperties(req, update);
        // 更新人
        update.setUpdateBy(req.getUpdateBy());
        // 更新secretKey
        updateSecretKey(req, exist, update);
        boolean success = this.updateById(update);
        AssertUtils.isTrue(success, "更新失败");
        return this.getById(req.getId());
    }

    @Override
    public void delete(Long id, String operator) {
        AssertUtils.isNotNull(id, "id不能为空");
        // 判断是否存在
        PaasInstancePO exist = this.getById(id);
        AssertUtils.isNotNull(exist, "信息不存在");
        // delete
        boolean success = this.removeById(id);
        // 删除关联应用
        RelationSvrPaasSaveReq relationSvrPaasSaveReq = new RelationSvrPaasSaveReq()
                .setGroupId(exist.getGroupId())
                .setInstanceId(exist.getInstanceId())
                .setEnv(exist.getEnv())
                .setServices(new ArrayList<>());
        relationSvrPaasService.save(relationSvrPaasSaveReq);
        AssertUtils.isTrue(success, "删除失败");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveOrUpdate(PaasInstanceSaveOrUpdateReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        AssertUtils.isNotNull(req.getGroupId(), "业务组ID不能为空");
        AssertUtils.isNotBlank(req.getInstanceId(), "实例ID不能为空");

        // 查询是否存在
        PaasInstancePO exist = this.getOne(
                new LambdaQueryWrapper<PaasInstancePO>()
                        .eq(PaasInstancePO::getGroupId, req.getGroupId())
                        .eq(PaasInstancePO::getInstanceId, req.getInstanceId())
                        .last("LIMIT 1")
        );

        if (exist != null) {
            // 存在则更新
            PaasInstancePO paasInstancePO = new PaasInstancePO();
            BeanUtils.copyProperties(req, paasInstancePO);
            paasInstancePO.setId(exist.getId());
            this.updateById(paasInstancePO);
            return true;
        } else {
            // 不存在则插入
            PaasInstanceAddReq addReq = new PaasInstanceAddReq();
            BeanUtils.copyProperties(req, addReq);
            ArrayList<PaasInstanceAddReq.InstanceInfo> instances = new ArrayList<>();
            addReq.setInstances(instances);

            PaasInstanceAddReq.InstanceInfo instanceInfo = new PaasInstanceAddReq.InstanceInfo();
            instanceInfo.setInstanceId(req.getInstanceId());
            instances.add(instanceInfo);
            List<PaasInstancePO> insert = this.insert(addReq);
            return true;
        }
    }

    @Override
    public List<PaasInstancePO> listAll() {
        return this.list(new LambdaQueryWrapper<PaasInstancePO>()
                .eq(PaasInstancePO::getStatus, ConfigStatusEnum.ENABLED.getCode())
        );
    }

    @Override
    public Page<PaasInstancePO> page(PaasInstancePageReq req) {
        if (req == null || StringUtils.isBlank(req.getEnv())) {
            return null;
        }
        return this.page(new Page<>(req.getPageNo(), req.getPageSize()), new LambdaQueryWrapper<PaasInstancePO>()
                .eq(req.getGroupId() != null, PaasInstancePO::getGroupId, req.getGroupId())
                .eq(StringUtils.isNotBlank(req.getStatus()), PaasInstancePO::getStatus, req.getStatus())
                .eq(StringUtils.isNotBlank(req.getName()), PaasInstancePO::getName, req.getName())
                .eq(StringUtils.isNotBlank(req.getInstanceId()), PaasInstancePO::getInstanceId, req.getInstanceId())
                .eq(StringUtils.isNotBlank(req.getRegion()), PaasInstancePO::getRegion, req.getRegion())
                .eq(StringUtils.isNotBlank(req.getIp()), PaasInstancePO::getIp, req.getIp())
                .eq(StringUtils.isNotBlank(req.getEnv()), PaasInstancePO::getEnv, req.getEnv())
                .eq(Objects.nonNull(req.getPort()), PaasInstancePO::getPort, req.getPort())
                .eq(StringUtils.isNotBlank(req.getType()), PaasInstancePO::getType, req.getType())
                .eq(StringUtils.isNotBlank(req.getTeamGroup()), PaasInstancePO::getTeamGroup, req.getTeamGroup())
                .orderByDesc(PaasInstancePO::getId)
        );
    }

    @Override
    public List<RegionDTO> listRegion() {
        return regionList;
    }

    @Override
    public Page<TencentPaasInstanceDTO> queryTencentInstance(TencentInstancePageReq req) {
        Page<TencentPaasInstanceDTO> page = new Page<>(req.getPageNo(), req.getPageSize());
        Long groupId = req.getGroupId();
        AssertUtils.isNotNull(groupId, "业务组ID不能为空");
        AssertUtils.isNotBlank(req.getSecretId(), "秘钥ID不能为空");
        AssertUtils.isNotBlank(req.getSecretKey(), "秘钥Key不能为空");
        // 实例类型
        PaasTypeEnum paasTypeEnum = PaasTypeEnum.getByCode(req.getType());
        AssertUtils.isNotNull(paasTypeEnum, "实例类型不能为空");
        // 区域
        String region = req.getRegion();
        // 默认给个深圳的区域
        if (StringUtils.isBlank(region)) {
            req.setRegion(collectorConfig.getDefaultRegion());
        }
        String endpoint;
        // 判断是否已经存储了秘钥是否内部还是外部
        PaasAppKeyPO paasAppKey = paasAppKeyService.queryDefaultAppKey(req.getSecretId());
        if (paasAppKey == null) {
            endpoint = tencentcloudService.getEndpoint(req.getSecretId(), req.getSecretKey());
            // 保存记录
            paasAppKeyService.addOrUpdateDefaultAppKey(req.getSecretId(), req.getSecretKey(), endpoint);
        } else {
            endpoint = paasAppKey.getEndpoint();
        }

        // 查询
        switch (paasTypeEnum) {
            case CDB:
                page = listCdbInstances(req, endpoint);
                break;
            case TDSQL:
                page = listTdsqlInstances(req, endpoint);
                break;
            case REDIS:
                page = listRedisInstances(req, endpoint);
                break;
            case ES:
                page = listEsInstances(req, endpoint);
                break;
            case ETCD:
                page = listEtcdInstances(req, endpoint);
                break;
            case CKAFKA:
                page = listCkafkaInstances(req, endpoint);
                break;
            case PGSQL:
                page = listPgsqlInstances(req, endpoint);
                break;
            default:
                break;
        }
        List<RegionDTO> regionList = this.listRegion();
        if (CollectionUtils.isNotEmpty(page.getRecords())) {
            Map<String, RegionDTO> map = new HashMap<>();
            if (CollectionUtils.isNotEmpty(regionList)) {
                map = regionList.stream().collect(Collectors.toMap(RegionDTO::getRegion, o -> o, (o1, o2) -> o1));
            }
            // 地域信息
            for (TencentPaasInstanceDTO record : page.getRecords()) {
                RegionDTO regionDTO = map.get(record.getRegion());
                record.setRegionCname(record.getRegion());
                if (regionDTO != null) {
                    record.setRegionCname(regionDTO.getName());
                }
            }
        }
        return page;
    }

    @Override
    public List<PaasInstancePO> listByInstanceId(String env, List<String> instanceIds) {
        if (CollectionUtils.isEmpty(instanceIds)) {
            return null;
        }
        return this.list(new LambdaQueryWrapper<PaasInstancePO>()
                .eq(PaasInstancePO::getStatus, ConfigStatusEnum.ENABLED.getCode())
                .eq(PaasInstancePO::getEnv, env)
                .in(PaasInstancePO::getInstanceId, instanceIds));
    }

    @Override
    public List<PaasInstanceTypePO> countByType(String env, Long groupId) {
        if (groupId == null || StringUtils.isBlank(env)) {
            return null;
        }
        return this.getBaseMapper().countByType(env, groupId);
    }

    @Override
    public List<PaasInstancePO> listByInstanceIpList(String env, List<String> ips) {
        if (StringUtils.isBlank(env) || CollectionUtils.isEmpty(ips)) {
            return null;
        }
        return this.list(new LambdaQueryWrapper<PaasInstancePO>()
                .eq(PaasInstancePO::getStatus, ConfigStatusEnum.ENABLED.getCode())
                .eq(PaasInstancePO::getEnv, env)
                .in(PaasInstancePO::getIp, ips));
    }

    @Override
    public List<PaasInstancePO> listByInstanceIpList(List<String> ips) {
        if (CollectionUtils.isEmpty(ips)) {
            return null;
        }
        return this.list(new LambdaQueryWrapper<PaasInstancePO>()
                .eq(PaasInstancePO::getStatus, ConfigStatusEnum.ENABLED.getCode())
                .in(PaasInstancePO::getIp, ips));
    }

    @Override
    public List<PaasInstancePO> listByGroupId(Long groupId, String env) {
        if (groupId == null || StringUtils.isBlank(env)) {
            return null;
        }
        return this.list(new LambdaQueryWrapper<PaasInstancePO>()
                .eq(PaasInstancePO::getGroupId, groupId)
                .eq(PaasInstancePO::getEnv, env)
        );
    }

    @Override
    public List<PaasInstancePO> listByEnv(String env) {
        if (StringUtils.isBlank(env)) {
            return null;
        }
        return this.list(new LambdaQueryWrapper<PaasInstancePO>()
                .eq(PaasInstancePO::getEnv, env)
                .eq(PaasInstancePO::getStatus, ConfigStatusEnum.ENABLED.getCode())
        );
    }


    /**
     * tdsql 查询
     *
     * @param req
     * @return
     */
    private Page<TencentPaasInstanceDTO> listTdsqlInstances(TencentInstancePageReq req, String endpoint) {
        Page<TencentPaasInstanceDTO> page = new Page<>(req.getPageNo(), req.getPageSize());
        List<TencentPaasInstanceDTO> list = new ArrayList<>();
        TdsqlInstancesReq instancesReq = new TdsqlInstancesReq();
        BeanUtils.copyProperties(req, instancesReq);
        instancesReq.setRegion(req.getRegion());
        instancesReq.setPageNo(req.getPageNo());
        instancesReq.setPageSize(req.getPageSize());
        instancesReq.setInstanceIds(req.getInstanceIds());
        instancesReq.setIp(req.getIp());
        DescribeDCDBInstancesResponse response = tencentcloudService.listTdsqlInstances(req.getSecretId(), req.getSecretKey(), instancesReq, endpoint);
        if (response == null || response.getInstances() == null) {
            page.setTotal(0);
            return page;
        }
        DCDBInstanceInfo[] instances = response.getInstances();
        for (DCDBInstanceInfo instance : instances) {
            TencentPaasInstanceDTO dto = new TencentPaasInstanceDTO()
                    .setInstanceId(instance.getInstanceId())
                    .setRegion(instance.getRegion())
                    .setIp(instance.getVip())
                    .setPort(instance.getVport().intValue())
                    .setStatus(instance.getStatus().intValue())
                    .setInstanceName(instance.getInstanceName())
                    .setStatusDesc(instance.getStatusDesc());
            list.add(dto);
        }
        page.setTotal(response.getTotalCount());
        page.setRecords(list);
        return page;
    }

    /**
     * cdb 查询
     *
     * @param req
     * @return
     */
    private Page<TencentPaasInstanceDTO> listCdbInstances(TencentInstancePageReq req, String endpoint) {
        Page<TencentPaasInstanceDTO> page = new Page<>(req.getPageNo(), req.getPageSize());
        List<TencentPaasInstanceDTO> list = new ArrayList<>();
        CdbInstancesReq instancesReq = new CdbInstancesReq();
        BeanUtils.copyProperties(req, instancesReq);
        instancesReq.setRegion(req.getRegion());
        instancesReq.setPageNo(req.getPageNo());
        instancesReq.setPageSize(req.getPageSize());
        instancesReq.setInstanceIds(req.getInstanceIds());
        instancesReq.setIp(req.getIp());
        DescribeDBInstancesResponse response = tencentcloudService.listCdbInstances(req.getSecretId(), req.getSecretKey(), instancesReq, endpoint);
        if (response == null || response.getItems() == null) {
            page.setTotal(0);
            return page;
        }
        InstanceInfo[] instances = response.getItems();
        for (InstanceInfo instance : instances) {
            TencentPaasInstanceDTO dto = new TencentPaasInstanceDTO()
                    .setInstanceId(instance.getInstanceId())
                    .setRegion(instance.getRegion())
                    .setIp(instance.getVip())
                    .setPort(instance.getVport().intValue())
                    .setInstanceName(instance.getInstanceName())
                    .setStatus(instance.getStatus().intValue())
                    .setStatusDesc(1 == instance.getStatus() ? "运行中" : "异常");
            list.add(dto);
        }
        page.setTotal(response.getTotalCount());
        page.setRecords(list);
        return page;
    }

    /**
     * PostgreSQL查询
     */
    private Page<TencentPaasInstanceDTO> listPgsqlInstances(TencentInstancePageReq req, String endpoint) {
        Page<TencentPaasInstanceDTO> page = new Page<>(req.getPageNo(), req.getPageSize());
        PgsqlInstancesReq instancesReq = new PgsqlInstancesReq();
        BeanUtils.copyProperties(req, instancesReq);
        com.tencentcloudapi.postgres.v20170312.models.DescribeDBInstancesResponse response =
                tencentcloudService.listPgsqlInstances(req.getSecretId(), req.getSecretKey(), instancesReq, endpoint);
        if (response == null || response.getDBInstanceSet() == null) {
            page.setTotal(0);
            return page;
        }
        List<TencentPaasInstanceDTO> list = new ArrayList<>();
        for (DBInstance instance : response.getDBInstanceSet()) {
            boolean running = "running".equalsIgnoreCase(instance.getDBInstanceStatus());
            TencentPaasInstanceDTO dto = new TencentPaasInstanceDTO()
                    .setInstanceId(instance.getDBInstanceId())
                    .setInstanceName(instance.getDBInstanceName())
                    .setRegion(StringUtils.defaultIfBlank(instance.getRegion(), req.getRegion()))
                    .setStatus(running ? 1 : 0)
                    .setStatusDesc(running ? "运行中" : instance.getDBInstanceStatus());
            DBInstanceNetInfo selectedNetwork = null;
            if (instance.getDBInstanceNetInfo() != null) {
                for (DBInstanceNetInfo network : instance.getDBInstanceNetInfo()) {
                    if (network == null || !"opened".equalsIgnoreCase(network.getStatus())
                            || StringUtils.isBlank(network.getIp())) {
                        continue;
                    }
                    if ("private".equalsIgnoreCase(network.getNetType())) {
                        selectedNetwork = network;
                        break;
                    }
                    if (selectedNetwork == null && "inner".equalsIgnoreCase(network.getNetType())) {
                        selectedNetwork = network;
                    }
                }
            }
            if (selectedNetwork != null) {
                dto.setIp(selectedNetwork.getIp())
                        .setPort(selectedNetwork.getPort() == null ? null : selectedNetwork.getPort().intValue());
            }
            list.add(dto);
        }
        page.setTotal(response.getTotalCount() == null ? list.size() : response.getTotalCount());
        page.setRecords(list);
        return page;
    }

    /**
     * redis 查询
     *
     * @param req
     * @return
     */
    private Page<TencentPaasInstanceDTO> listRedisInstances(TencentInstancePageReq req, String endpoint) {
        Page<TencentPaasInstanceDTO> page = new Page<>(req.getPageNo(), req.getPageSize());
        List<TencentPaasInstanceDTO> list = new ArrayList<>();
        RedisInstancesReq instancesReq = new RedisInstancesReq();
        BeanUtils.copyProperties(req, instancesReq);
        instancesReq.setRegion(req.getRegion());
        instancesReq.setPageNo(req.getPageNo());
        instancesReq.setPageSize(req.getPageSize());
        instancesReq.setInstanceIds(req.getInstanceIds());
        instancesReq.setIp(req.getIp());
        DescribeInstancesResponse response = tencentcloudService.listReidsInstances(req.getSecretId(), req.getSecretKey(), instancesReq, endpoint);
        if (response == null || response.getInstanceSet() == null) {
            page.setTotal(0);
            return page;
        }
        InstanceSet[] instances = response.getInstanceSet();
        for (InstanceSet instance : instances) {
            TencentPaasInstanceDTO dto = new TencentPaasInstanceDTO()
                    .setInstanceId(instance.getInstanceId())
                    .setRegion(instance.getRegion())
                    .setIp(instance.getWanIp())
                    .setPort(instance.getPort().intValue())
                    .setInstanceName(instance.getInstanceName())
                    .setStatus(instance.getStatus().intValue())
                    .setStatusDesc("");
            list.add(dto);
        }
        page.setTotal(response.getTotalCount());
        page.setRecords(list);
        return page;
    }

    /**
     * es 查询
     *
     * @param req
     * @return
     */
    private Page<TencentPaasInstanceDTO> listEsInstances(TencentInstancePageReq req, String endpoint) {
        Page<TencentPaasInstanceDTO> page = new Page<>(req.getPageNo(), req.getPageSize());
        List<TencentPaasInstanceDTO> tencentPaasInstanceDTOS = new ArrayList<>();
        EsInstancesReq instancesReq = new EsInstancesReq();
        BeanUtils.copyProperties(req, instancesReq);
        instancesReq.setRegion(req.getRegion());
        instancesReq.setPageNo(req.getPageNo());
        instancesReq.setPageSize(req.getPageSize());
        instancesReq.setInstanceIds(req.getInstanceIds());
        instancesReq.setIp(req.getIp());
        com.tencentcloudapi.es.v20180416.models.DescribeInstancesResponse response = tencentcloudService.listEsInstances(req.getSecretId(), req.getSecretKey(), instancesReq, endpoint);
        if (response == null || response.getInstanceList() == null) {
            page.setTotal(0);
            return page;
        }
        com.tencentcloudapi.es.v20180416.models.InstanceInfo[] instances = response.getInstanceList();
        for (com.tencentcloudapi.es.v20180416.models.InstanceInfo instance : instances) {
            TencentPaasInstanceDTO dto = new TencentPaasInstanceDTO()
                    .setInstanceId(instance.getInstanceId())
                    .setRegion(instance.getRegion())
                    .setIp(instance.getEsVip())
                    .setPort(instance.getEsPort().intValue())
                    .setInstanceName(instance.getInstanceName())
                    .setStatus(instance.getStatus().intValue())
                    .setStatusDesc(1 == instance.getStatus() ? "运行中" : "异常");
            tencentPaasInstanceDTOS.add(dto);
        }
        page.setTotal(response.getTotalCount());
        page.setRecords(tencentPaasInstanceDTOS);
        return page;
    }

    /**
     * etcd 查询
     *
     * @param req
     * @return
     */
    private Page<TencentPaasInstanceDTO> listEtcdInstances(TencentInstancePageReq req, String endpoint) {
        Page<TencentPaasInstanceDTO> page = new Page<>(req.getPageNo(), req.getPageSize());
        List<TencentPaasInstanceDTO> tencentPaasInstanceDTOS = new ArrayList<>();
        EtcdInstancesReq instancesReq = new EtcdInstancesReq();
        BeanUtils.copyProperties(req, instancesReq);
        instancesReq.setRegion(req.getRegion());
        instancesReq.setPageNo(req.getPageNo());
        instancesReq.setPageSize(req.getPageSize());
        instancesReq.setInstanceIds(req.getInstanceIds());
        instancesReq.setIp(req.getIp());
        DescribeEtcdInstancesResponse response = tencentcloudService.listEtcdInstances(req.getSecretId(), req.getSecretKey(), instancesReq, endpoint);
        if (response == null || response.getEtcds() == null) {
            page.setTotal(0);
            return page;
        }
        Etcd[] instances = response.getEtcds();
        for (Etcd instance : instances) {
            TencentPaasInstanceDTO dto = new TencentPaasInstanceDTO()
                    .setInstanceId(instance.getInstanceId())
                    .setRegion(req.getRegion())
//                    .setIp(instance.getVpcId())
//                    .setPort(instance.getVport().intValue())
                    .setInstanceName(instance.getName())
                    .setStatus("running".equalsIgnoreCase(instance.getStatus()) ? 1 : 0)
                    .setStatusDesc("running".equalsIgnoreCase(instance.getStatus()) ? "运行中" : "异常");
            tencentPaasInstanceDTOS.add(dto);
        }
        page.setTotal(response.getTotalCount());
        page.setRecords(tencentPaasInstanceDTOS);
        return page;
    }

    /**
     * ckafka 查询
     *
     * @param req
     * @return
     */
    private Page<TencentPaasInstanceDTO> listCkafkaInstances(TencentInstancePageReq req, String endpoint) {
        Page<TencentPaasInstanceDTO> page = new Page<>(req.getPageNo(), req.getPageSize());
        List<TencentPaasInstanceDTO> tencentPaasInstanceDTOS = new ArrayList<>();
        CkafkaInstancesReq instancesReq = new CkafkaInstancesReq();
        BeanUtils.copyProperties(req, instancesReq);
        instancesReq.setRegion(req.getRegion());
        instancesReq.setPageNo(req.getPageNo());
        instancesReq.setPageSize(req.getPageSize());
//        instancesReq.setInstanceId(req.getInstanceIds());
        instancesReq.setIp(req.getIp());
        DescribeInstancesDetailResponse response = tencentcloudService.listCkafkaInstances(req.getSecretId(), req.getSecretKey(), instancesReq, endpoint);
        if (response == null || response.getResult() == null) {
            page.setTotal(0);
            return page;
        }
        InstanceDetailResponse result = response.getResult();
        com.tencentcloudapi.ckafka.v20190819.models.InstanceDetail[] instances = result.getInstanceList();
        for (com.tencentcloudapi.ckafka.v20190819.models.InstanceDetail instance : instances) {
            TencentPaasInstanceDTO dto = new TencentPaasInstanceDTO()
                    .setInstanceId(instance.getInstanceId())
                    .setRegion(req.getRegion())
                    .setIp(instance.getVip())
                    .setPort(NumberUtils.toInt(instance.getVport(),-1))
                    .setInstanceName(instance.getInstanceName())
                    .setStatus(instance.getStatus().intValue())
                    .setStatusDesc(1 == instance.getStatus().intValue() ? "运行中" : "异常");
            tencentPaasInstanceDTOS.add(dto);
        }
        page.setTotal(result.getTotalCount());
        page.setRecords(tencentPaasInstanceDTOS);
        return page;
    }

    /**
     * 更新secretKey
     *
     * @param req
     * @param exist
     * @param update
     */
    private void updateSecretKey(PaasInstanceUpdateReq req, PaasInstancePO exist, PaasInstancePO update) {
        // 修改秘钥
        boolean updateSecret = false;
        String secretId = exist.getSecretId();
        String secretKey = exist.getSecretKey();
        if (StringUtils.isNotBlank(req.getSecretId())) {
            if (req.getSecretId().equals(exist.getSecretId())) {
                update.setSecretId(null);
            } else {
                updateSecret = true;
                secretId = req.getSecretId();
            }
        }
        if (StringUtils.isNotBlank(req.getSecretKey())) {
            // 如果秘钥没有变化，则不需要更新秘钥
            if (req.getSecretKey().equals(PaasInstancePO.maskKey(exist.getSecretKey()))) {
                update.setSecretKey(null);
            } else {
                updateSecret = true;
                secretKey = req.getSecretKey();
            }
        }
        if (updateSecret) {
            // 更新秘钥
            String endpoint = tencentcloudService.getEndpoint(req.getSecretId(), req.getSecretKey());
            paasAppKeyService.addOrUpdateDefaultAppKey(secretId, secretKey, endpoint);
        }
    }
}
