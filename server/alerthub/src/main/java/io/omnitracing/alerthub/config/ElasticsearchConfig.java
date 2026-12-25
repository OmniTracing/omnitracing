package io.omnitracing.alerthub.config;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestClientBuilder;
import org.elasticsearch.client.RestHighLevelClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Arrays;
import java.util.Objects;

/**
 * @create 2024/1/25 17:03
 * @description es 配置类
 */
@Configuration
public class ElasticsearchConfig {

    @Value("${elasticsearch.host:}")
    private String host;

    @Value("${elasticsearch.cluster.host:}")
    private String elasticSearchHosts;

    @Value("${elasticsearch.port:9200}")
    private int port;

    @Value("${elasticsearch.auth.user:}")
    private String elasticUser;

    @Value("${elasticsearch.max.connection:300}")
    private Integer elasticMaxConnection;

    @Value("${elasticsearch.max.perRoute:200}")
    private Integer elasticMaxConnPerRoute;

    @Value("${elasticsearch.auth.pwd:}")
    private String elasticPassword;

    @Value("${elasticsearch.connTimeout:30000}")
    private Integer connTimeout;

    @Value("${elasticsearch.socketTimeout:30000}")
    private Integer socketTimeout;

    @Value("${elasticsearch.connectionRequestTimeout:30000}")
    private Integer connectionRequestTimeout;

    @Bean(destroyMethod = "close")
    public RestHighLevelClient restHighLevelClient() {
        final CredentialsProvider credentialsProvider = new BasicCredentialsProvider();
        credentialsProvider.setCredentials(AuthScope.ANY,
                new UsernamePasswordCredentials(elasticUser, elasticPassword));
        HttpHost[] httpHosts = null;
        if (StringUtils.isNotBlank(elasticSearchHosts)) {
            httpHosts = Arrays.stream(elasticSearchHosts.split(","))
                    .map(host -> {
                        String[] ipPort = host.split(":");
                        return new HttpHost(ipPort[0], Integer.parseInt(ipPort[1]));
                    })
                    .filter(Objects::nonNull).toArray(HttpHost[]::new);
        } else {
            httpHosts = new HttpHost[]{new HttpHost(host, port)};
        }
        RestClientBuilder builder = RestClient.builder(httpHosts)
                .setHttpClientConfigCallback(httpClientBuilder -> {
                    httpClientBuilder.disableAuthCaching();
                    // httpclient连接数配置
                    httpClientBuilder.setMaxConnTotal(elasticMaxConnection);
                    // 每个路由（指向特定主机和端口的连接）的最大连接数
                    httpClientBuilder.setMaxConnPerRoute(elasticMaxConnPerRoute);
                    // httpclient保活策略
                    httpClientBuilder.setKeepAliveStrategy(((response, context) -> Duration.ofMinutes(5).toMillis()));
                    // 账号密码登录
                    httpClientBuilder.setDefaultCredentialsProvider(credentialsProvider);
                    return httpClientBuilder;
                })
                .setRequestConfigCallback(requestConfigBuilder -> requestConfigBuilder
                        .setConnectTimeout(connTimeout)
                        .setSocketTimeout(socketTimeout)
                        .setConnectionRequestTimeout(connectionRequestTimeout));
        return new RestHighLevelClient(builder);
    }
}
