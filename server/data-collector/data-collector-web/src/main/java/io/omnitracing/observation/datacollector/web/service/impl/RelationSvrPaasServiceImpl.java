package io.omnitracing.observation.datacollector.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.observation.datacollector.dto.req.RelationSvrPaasSaveReq;
import io.omnitracing.observation.datacollector.web.mapper.ServicePaasInstanceRelationMapper;
import io.omnitracing.observation.datacollector.web.model.ServicePaasInstanceRelationPO;
import io.omnitracing.observation.datacollector.web.service.RelationSvrPaasService;
import io.omnitracing.observation.datacollector.web.util.AssertUtils;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class RelationSvrPaasServiceImpl extends ServiceImpl<ServicePaasInstanceRelationMapper, ServicePaasInstanceRelationPO> implements RelationSvrPaasService {

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(RelationSvrPaasSaveReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        Long groupId = req.getGroupId();
        List<String> services = req.getServices();
        String instanceId = req.getInstanceId();
        String env = req.getEnv();
        AssertUtils.isNotNull(groupId, "分组不能为空");
        AssertUtils.isNotBlank(instanceId, "实例不能为空");
//        AssertUtils.isNotEmpty(services, "服务名不能为空");
        AssertUtils.isNotBlank(env, "环境不能为空");

        // 保存为空，删除
        if (CollectionUtils.isEmpty(services)) {
            List<ServicePaasInstanceRelationPO> existList = this.list(new LambdaQueryWrapper<ServicePaasInstanceRelationPO>()
                    .eq(ServicePaasInstanceRelationPO::getGroupId, groupId)
                    .eq(ServicePaasInstanceRelationPO::getInstanceId, instanceId)
            );
            if (CollectionUtils.isEmpty(existList)) {
                return;
            }
            this.removeByIds(existList.stream().map(ServicePaasInstanceRelationPO::getId).collect(Collectors.toList()));
            return;
        }
        List<ServicePaasInstanceRelationPO> list = this.list(new LambdaQueryWrapper<ServicePaasInstanceRelationPO>()
                .eq(ServicePaasInstanceRelationPO::getGroupId, groupId)
                .eq(ServicePaasInstanceRelationPO::getInstanceId, instanceId)
                .eq(ServicePaasInstanceRelationPO::getEnv, env));
        if (list == null) {
            list = new ArrayList<>();
        }
        // 删除已经存在的
        List<String> existServiceList = list.stream().map(ServicePaasInstanceRelationPO::getServiceName).collect(Collectors.toList());
        List<String> delServiceList = existServiceList.stream().filter(o -> !services.contains(o)).collect(Collectors.toList());
        Date now = new Date();
        List<ServicePaasInstanceRelationPO> insertList = new ArrayList<>();
        for (String service : services) {
            // 过滤已经存在的
            if (existServiceList.contains(service)) {
                continue;
            }
            insertList.add(new ServicePaasInstanceRelationPO()
                    .setGroupId(groupId)
                    .setInstanceId(instanceId)
                    .setServiceName(service)
                    .setEnv(env)
                    .setCreateAt(now)
                    .setUpdateAt(now)
                    .setCreateBy(req.getCreateBy())
                    .setUpdateBy(req.getCreateBy()));
        }
        // 删除已经存在的
        if (CollectionUtils.isNotEmpty(delServiceList)) {
            List<ServicePaasInstanceRelationPO> existList = this.list(new LambdaQueryWrapper<ServicePaasInstanceRelationPO>()
                    .eq(ServicePaasInstanceRelationPO::getGroupId, groupId)
                    .eq(ServicePaasInstanceRelationPO::getInstanceId, instanceId)
                    .in(ServicePaasInstanceRelationPO::getServiceName, delServiceList));
            if (CollectionUtils.isNotEmpty(existList)) {
                this.removeByIds(existList.stream().map(ServicePaasInstanceRelationPO::getId).collect(Collectors.toList()));
            }
        }
        // 插入新增的
        if (CollectionUtils.isNotEmpty(insertList)) {
            this.saveBatch(insertList);
        }
    }

    @Override
    public List<ServicePaasInstanceRelationPO> listAllByGroupId(String env, Long groupId) {
        if (groupId == null) {
            return new ArrayList<>();
        }
        return this.list(new LambdaQueryWrapper<ServicePaasInstanceRelationPO>()
                .eq(ServicePaasInstanceRelationPO::getGroupId, groupId)
                .eq(ServicePaasInstanceRelationPO::getEnv, env)
        );
    }

    @Override
    public List<ServicePaasInstanceRelationPO> listAll(String env) {
        if (StringUtils.isEmpty(env)) {
            return new ArrayList<>();
        }
        return this.list(new LambdaQueryWrapper<ServicePaasInstanceRelationPO>()
                .eq(ServicePaasInstanceRelationPO::getEnv, env)
        );
    }
}




