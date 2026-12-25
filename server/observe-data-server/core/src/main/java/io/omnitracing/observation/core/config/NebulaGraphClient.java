package io.omnitracing.observation.core.config;

import com.vesoft.nebula.client.graph.NebulaPoolConfig;
import com.vesoft.nebula.client.graph.data.HostAddress;
import com.vesoft.nebula.client.graph.data.ResultSet;
import com.vesoft.nebula.client.graph.exception.IOErrorException;
import com.vesoft.nebula.client.graph.net.NebulaPool;
import com.vesoft.nebula.client.graph.net.Session;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;

import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;

/**
 * @date 2026/8/10
 * @description nebula graph 客户端
 */
@Slf4j
@Builder
public class NebulaGraphClient implements DisposableBean {

    /**
     * 连接池
     */
    private NebulaPool nebulaPool;

    /**
     * 配置
     */
    private NebulaGraphConfig nebulaGraphConfig;

    /**
     * 初始化连接池
     *
     * @throws UnknownHostException
     */
    public void init() throws UnknownHostException {
        nebulaPool = new NebulaPool();
        NebulaPoolConfig nebulaPoolConfig = new NebulaPoolConfig();
        nebulaPoolConfig.setMaxConnSize(nebulaGraphConfig.getMaxConnections());
        List<HostAddress> addresses = Arrays.asList(new HostAddress(nebulaGraphConfig.getHost(), nebulaGraphConfig.getPort()));
        Boolean initResult = nebulaPool.init(addresses, nebulaPoolConfig);
        if (!initResult) {
            log.error("nebula pool init failed");
            throw new RuntimeException("nebula pool init failed.");
        }

        log.info("nebula pool init success,username:{}, max connections:{}",nebulaGraphConfig.getUsername(),
                nebulaGraphConfig.getMaxConnections());
    }

    /**
     * 执行nGQL
     *
     * @param nGQL
     * @return
     */
    public ResultSet executeNGql(String nGQL) {
        if (nebulaPool == null) {
            throw new IllegalStateException("nebula graph pool is not initialized");
        }
        log.info("nebula execute nGQL:{}", nGQL);
        Session session = getSession();
        ResultSet resultSet = null;
        try {
            resultSet = session.execute(nGQL);
            return resultSet;
        } catch (IOErrorException e) {
            throw new RuntimeException(e);
        } finally {
            releaseSession(session);
        }
    }

    /**
     * 从连接池获取会话
     *
     * @return
     * @throws Exception
     */
    public Session getSession() {
        try {
            Session session = nebulaPool.getSession(nebulaGraphConfig.getUsername(), nebulaGraphConfig.getPassword(), true);
            // 切换到指定空间
            session.execute("use " + nebulaGraphConfig.getSpace());
            return session;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 返回会话连接
     *
     * @param session
     * @throws Exception
     */
    public void releaseSession(Session session) {
        if (session != null) {
            session.release();
        }
    }

    @Override
    public void destroy() {
        if (nebulaPool != null) {
            nebulaPool.close();
        }
    }
}
