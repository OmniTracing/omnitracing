package io.omnitracing.alerthub.client.datacollector;

import com.fasterxml.jackson.core.type.TypeReference;
import io.omnitracing.alerthub.client.datacollector.dto.PageResponseDto;
import io.omnitracing.alerthub.client.datacollector.dto.PaasInstanceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.RegionDTO;
import io.omnitracing.alerthub.client.datacollector.dto.RelationSvrPaasDTO;
import io.omnitracing.alerthub.client.datacollector.dto.TencentPaasInstanceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.UserSqlAdviceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstancePageReq;
import io.omnitracing.alerthub.util.JsonUtils;
import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;
import java.util.List;

/**
 * Envelope handling and wire-field names against the exact JSON data-collector's
 * {@code BaseResponse} / {@code PageResponseDto} produce.
 */
public class DataCollectorClientTest {

    private static final TypeReference<DataCollectorClient.Envelope<List<PaasInstanceDTO>>> INSTANCE_LIST =
            new TypeReference<DataCollectorClient.Envelope<List<PaasInstanceDTO>>>() { };
    private static final TypeReference<DataCollectorClient.Envelope<PageResponseDto<PaasInstanceDTO>>> INSTANCE_PAGE =
            new TypeReference<DataCollectorClient.Envelope<PageResponseDto<PaasInstanceDTO>>>() { };
    private static final TypeReference<DataCollectorClient.Envelope<List<RegionDTO>>> REGION_LIST =
            new TypeReference<DataCollectorClient.Envelope<List<RegionDTO>>>() { };
    private static final TypeReference<DataCollectorClient.Envelope<UserSqlAdviceDTO>> SQL_ADVICE =
            new TypeReference<DataCollectorClient.Envelope<UserSqlAdviceDTO>>() { };

    @Test
    public void unwrapsSuccessEnvelope() throws IOException {
        String json = "{\"code\":\"200\",\"message\":\"success\","
                + "\"data\":[{\"instanceId\":\"cdb-1\",\"ip\":\"192.0.2.1\",\"port\":3306,\"env\":\"prod\"}]}";
        List<PaasInstanceDTO> list = DataCollectorClient.unwrap("/x", json, INSTANCE_LIST);
        Assert.assertEquals(1, list.size());
        Assert.assertEquals("cdb-1", list.get(0).getInstanceId());
        Assert.assertEquals(Integer.valueOf(3306), list.get(0).getPort());
    }

    @Test
    public void toleratesNullData() throws IOException {
        String json = "{\"code\":\"200\",\"message\":\"success\",\"data\":null}";
        Assert.assertNull(DataCollectorClient.unwrap("/x", json, INSTANCE_LIST));
        Assert.assertNull(DataCollectorClient.unwrap("/x", json, REGION_LIST));
    }

    @Test
    public void toleratesUnknownFields() throws IOException {
        // data-collector adding a field (or PageResponseDto sending its legacy code/message/isSuccess)
        // must not break alerthub.
        String json = "{\"code\":\"200\",\"message\":\"success\",\"traceId\":\"t\","
                + "\"data\":{\"pageNo\":2,\"pageSize\":20,\"totalCount\":35,"
                + "\"content\":[{\"instanceId\":\"cdb-1\",\"newField\":1}],\"success\":true}}";
        PageResponseDto<PaasInstanceDTO> page = DataCollectorClient.unwrap("/x", json, INSTANCE_PAGE);
        Assert.assertEquals(Integer.valueOf(2), page.getPageNo());
        Assert.assertEquals(Integer.valueOf(20), page.getPageSize());
        Assert.assertEquals(Integer.valueOf(35), page.getTotalCount());
        Assert.assertEquals("cdb-1", page.getContent().get(0).getInstanceId());
    }

    @Test
    public void emptyPageWrappedInEnvelope() throws IOException {
        String json = "{\"code\":\"200\",\"data\":{\"pageNo\":1,\"pageSize\":10,\"totalCount\":0,\"content\":[]}}";
        PageResponseDto<PaasInstanceDTO> page = DataCollectorClient.unwrap("/x", json, INSTANCE_PAGE);
        Assert.assertEquals(Integer.valueOf(0), page.getTotalCount());
        Assert.assertTrue(page.getContent().isEmpty());
    }

    @Test
    public void businessFailureBecomesIOException() {
        String json = "{\"code\":\"500\",\"message\":\"db down\"}";
        try {
            DataCollectorClient.unwrap("/x", json, INSTANCE_LIST);
            Assert.fail("expected IOException");
        } catch (IOException e) {
            Assert.assertTrue(e.getMessage().contains("code=500"));
            Assert.assertTrue(e.getMessage().contains("db down"));
        }
    }

    @Test
    public void integerZeroCodeIsNotSuccess() throws IOException {
        try {
            DataCollectorClient.unwrap("/x", "{\"code\":0,\"data\":[]}", INSTANCE_LIST);
            Assert.fail("expected IOException");
        } catch (IOException e) {
            Assert.assertTrue(e.getMessage().contains("code=0"));
        }
    }

    @Test(expected = IOException.class)
    public void emptyBodyIsFailure() throws IOException {
        DataCollectorClient.unwrap("/x", "", INSTANCE_LIST);
    }

    @Test(expected = IOException.class)
    public void malformedBodyIsFailure() throws IOException {
        DataCollectorClient.unwrap("/x", "<html>502 Bad Gateway</html>", INSTANCE_LIST);
    }

    @Test
    public void selectedFlagTravelsAsSelected() throws IOException {
        // data-collector's TencentPaasInstanceDTO (Lombok boolean isSelected) serializes as "selected";
        // the local copy must bind the same name or the selected flag silently drops.
        String json = "{\"code\":\"200\",\"data\":{\"pageNo\":1,\"pageSize\":10,\"totalCount\":1,"
                + "\"content\":[{\"instanceId\":\"cdb-1\",\"selected\":true}]}}";
        TypeReference<DataCollectorClient.Envelope<PageResponseDto<TencentPaasInstanceDTO>>> type =
                new TypeReference<DataCollectorClient.Envelope<PageResponseDto<TencentPaasInstanceDTO>>>() { };
        PageResponseDto<TencentPaasInstanceDTO> page = DataCollectorClient.unwrap("/x", json, type);
        Assert.assertTrue(page.getContent().get(0).isSelected());
    }

    @Test
    public void sqlAdviceDetailKeepsCamelCaseWireNames() throws IOException {
        // data-collector's controller returns its UserSqlAdviceDTO serialized by Jackson (camelCase),
        // not the raw Tencent Cloud "Keys" JSON.
        String json = "{\"code\":\"200\",\"data\":{\"sqlAdviceDetailDTOs\":["
                + "{\"tableName\":\"t\",\"tableSchema\":\"s\","
                + "\"keys\":[{\"SqlText\":\"add index\"}]}]}}";
        UserSqlAdviceDTO dto = DataCollectorClient.unwrap("/x", json, SQL_ADVICE);
        Assert.assertEquals(1, dto.getSqlAdviceDetailDTOs().size());
        Assert.assertEquals("add index", dto.getSqlAdviceDetailDTOs().get(0).getKeys().get(0).get("SqlText"));
    }

    @Test
    public void relationWireNames() throws IOException {
        TypeReference<DataCollectorClient.Envelope<List<RelationSvrPaasDTO>>> type =
                new TypeReference<DataCollectorClient.Envelope<List<RelationSvrPaasDTO>>>() { };
        String json = "{\"code\":\"200\",\"data\":[{\"groupId\":1,\"serviceName\":\"svc\","
                + "\"instanceId\":\"i1\",\"env\":\"uat\"}]}";
        RelationSvrPaasDTO dto = DataCollectorClient.unwrap("/x", json, type).get(0);
        Assert.assertEquals(Long.valueOf(1L), dto.getGroupId());
        Assert.assertEquals("svc", dto.getServiceName());
        Assert.assertEquals("i1", dto.getInstanceId());
        Assert.assertEquals("uat", dto.getEnv());
    }

    @Test
    public void requestSerializesPageQueryFields() {
        PaasInstancePageReq req = new PaasInstancePageReq();
        req.setGroupId(7L);
        req.setEnv("prod");
        req.setPageNo(2);
        req.setPageSize(500);
        String json = JsonUtils.toString(req);
        // PageQuery clamps pageSize (wire contract relied on by data-collector's MyBatis page).
        Assert.assertTrue(json.contains("\"pageSize\":100"));
        Assert.assertTrue(json.contains("\"pageNo\":2"));
        Assert.assertTrue(json.contains("\"groupId\":7"));
        Assert.assertTrue(json.contains("\"env\":\"prod\""));
    }

    @Test
    public void localEnvelopeSuccessSemanticsKeepJarBehaviour() {
        // The internal jar's BaseRpcResponse#success() was code.equals("0"); keep it for callers.
        Assert.assertTrue(new io.omnitracing.alerthub.client.datacollector.dto.BaseRpcResponse<Object>("0", "ok").success());
        Assert.assertTrue(new io.omnitracing.alerthub.client.datacollector.dto.BaseRpcResponse<Object>().success());
        Assert.assertFalse(new io.omnitracing.alerthub.client.datacollector.dto.BaseRpcResponse<Object>("200", "success").success());
    }
}
