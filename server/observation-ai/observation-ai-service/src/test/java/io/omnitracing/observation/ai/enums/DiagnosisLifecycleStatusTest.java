package io.omnitracing.observation.ai.enums;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link DiagnosisLifecycleStatus} 单元测试。
 *
 * <p>覆盖:</p>
 * <ul>
 *   <li>10 值集合完整(合并自 AgentTaskStatus 7 值 + SessionStatus 8 值去重:7+8-5=10)</li>
 *   <li>{@code isTerminal()}:仅 PENDING/RUNNING 非终态可迁出</li>
 *   <li>{@code isSchedulerInternal()}:SUCCEEDED/REJECTED 为调度内部值(不落库)</li>
 * </ul>
 *
 * @since M2.1 (Story 135358488 agent_task 合并)
 */
class DiagnosisLifecycleStatusTest {

    @Test
    void enumContainsAll10MergedValues() {
        List<String> names = Arrays.stream(DiagnosisLifecycleStatus.values())
                .map(Enum::name)
                .collect(Collectors.toList());

        assertEquals(10, names.size(), "合并后应有 10 个值(AgentTaskStatus 7 + SessionStatus 8 - 5 重复)");
        // AgentTaskStatus 7 值
        assertTrue(names.contains("PENDING"));
        assertTrue(names.contains("RUNNING"));
        assertTrue(names.contains("SUCCEEDED"));
        assertTrue(names.contains("FAILED"));
        assertTrue(names.contains("CANCELLED"));
        assertTrue(names.contains("LIMITED"));
        assertTrue(names.contains("REJECTED"));
        // SessionStatus 独有 3 值(DONE/SKIPPED/DEGRADED),其余 5 个与 AgentTaskStatus 重名
        assertTrue(names.contains("DONE"));
        assertTrue(names.contains("SKIPPED"));
        assertTrue(names.contains("DEGRADED"));
    }

    @Test
    void isTerminal_onlyPendingAndRunningAreNonTerminal() {
        // 仅 PENDING/RUNNING 可迁出(非终态)
        assertFalse(DiagnosisLifecycleStatus.PENDING.isTerminal());
        assertFalse(DiagnosisLifecycleStatus.RUNNING.isTerminal());

        // 其余 7 个均为终态(含调度内部值 SUCCEEDED/REJECTED,不会作为 from 出现)
        assertTrue(DiagnosisLifecycleStatus.SUCCEEDED.isTerminal());
        assertTrue(DiagnosisLifecycleStatus.DONE.isTerminal());
        assertTrue(DiagnosisLifecycleStatus.FAILED.isTerminal());
        assertTrue(DiagnosisLifecycleStatus.CANCELLED.isTerminal());
        assertTrue(DiagnosisLifecycleStatus.LIMITED.isTerminal());
        assertTrue(DiagnosisLifecycleStatus.REJECTED.isTerminal());
        assertTrue(DiagnosisLifecycleStatus.SKIPPED.isTerminal());
        assertTrue(DiagnosisLifecycleStatus.DEGRADED.isTerminal());
    }

    @Test
    void isSchedulerInternal_onlySucceededAndRejected() {
        // 调度内部值:不落库,在状态机出口转换为业务值
        assertTrue(DiagnosisLifecycleStatus.SUCCEEDED.isSchedulerInternal());
        assertTrue(DiagnosisLifecycleStatus.REJECTED.isSchedulerInternal());

        // 业务可见值(8 个落库值)
        assertFalse(DiagnosisLifecycleStatus.PENDING.isSchedulerInternal());
        assertFalse(DiagnosisLifecycleStatus.RUNNING.isSchedulerInternal());
        assertFalse(DiagnosisLifecycleStatus.DONE.isSchedulerInternal());
        assertFalse(DiagnosisLifecycleStatus.FAILED.isSchedulerInternal());
        assertFalse(DiagnosisLifecycleStatus.CANCELLED.isSchedulerInternal());
        assertFalse(DiagnosisLifecycleStatus.LIMITED.isSchedulerInternal());
        assertFalse(DiagnosisLifecycleStatus.SKIPPED.isSchedulerInternal());
        assertFalse(DiagnosisLifecycleStatus.DEGRADED.isSchedulerInternal());
    }

    @Test
    void schedulerInternalCount_is2_businessVisibleCount_is8() {
        long internal = Arrays.stream(DiagnosisLifecycleStatus.values())
                .filter(DiagnosisLifecycleStatus::isSchedulerInternal).count();
        assertEquals(2, internal, "调度内部值 2 个(SUCCEEDED/REJECTED)");

        long business = Arrays.stream(DiagnosisLifecycleStatus.values())
                .filter(s -> !s.isSchedulerInternal()).count();
        assertEquals(8, business, "业务可见落库值 8 个(与原 SessionStatus 落库值 1:1,不破坏契约)");
    }

    @Test
    void isReusable_onlyPendingRunningDone() {
        // P2-D07:可复用 = PENDING/RUNNING/DONE(本次诊断仍有效或进行中)
        assertTrue(DiagnosisLifecycleStatus.PENDING.isReusable());
        assertTrue(DiagnosisLifecycleStatus.RUNNING.isReusable());
        assertTrue(DiagnosisLifecycleStatus.DONE.isReusable());

        // 不可复用 = 已死状态(需重新触发新 attempt)
        assertFalse(DiagnosisLifecycleStatus.FAILED.isReusable());
        assertFalse(DiagnosisLifecycleStatus.CANCELLED.isReusable());
        assertFalse(DiagnosisLifecycleStatus.LIMITED.isReusable());
        assertFalse(DiagnosisLifecycleStatus.SKIPPED.isReusable());
        assertFalse(DiagnosisLifecycleStatus.DEGRADED.isReusable());
        // 调度内部值不会落库,也不会作为复用判断输入
        assertFalse(DiagnosisLifecycleStatus.SUCCEEDED.isReusable());
        assertFalse(DiagnosisLifecycleStatus.REJECTED.isReusable());
    }

    @Test
    void isReusableStatus_stringVariant_defensiveForNullAndUnknown() {
        assertTrue(DiagnosisLifecycleStatus.isReusableStatus("PENDING"));
        assertTrue(DiagnosisLifecycleStatus.isReusableStatus("RUNNING"));
        assertTrue(DiagnosisLifecycleStatus.isReusableStatus("DONE"));
        assertFalse(DiagnosisLifecycleStatus.isReusableStatus("FAILED"));
        assertFalse(DiagnosisLifecycleStatus.isReusableStatus("CANCELLED"));
        // 防御性:null / 未知值 → false(触发重新诊断自愈)
        assertFalse(DiagnosisLifecycleStatus.isReusableStatus(null));
        assertFalse(DiagnosisLifecycleStatus.isReusableStatus(""));
        assertFalse(DiagnosisLifecycleStatus.isReusableStatus("UNKNOWN_STATUS"));
    }
}
