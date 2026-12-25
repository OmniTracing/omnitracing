package io.omnitracing.flink.alerthub.incident.cdc.udf;

import org.apache.flink.table.annotation.DataTypeHint;
import org.apache.flink.table.annotation.FunctionHint;
import org.apache.flink.table.api.dataview.ListView;
import org.apache.flink.table.functions.AggregateFunction;
import org.apache.flink.types.Row;
import org.apache.flink.util.FlinkRuntimeException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@FunctionHint(output = @DataTypeHint("ARRAY<ROW<personId STRING, assignedAt BIGINT, ackAt BIGINT>>"))
public class ArrayAggFunction extends AggregateFunction<Row[], ArrayAggFunction.ArrayAggAccumulator> {


    /** Accumulator for ARRAY_AGG with retraction. */
    public static class ArrayAggAccumulator {
        public ListView<Row> list;
        public ListView<Row> retractList;

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            ArrayAggAccumulator that = (ArrayAggAccumulator) o;
            return Objects.equals(list, that.list) && Objects.equals(retractList, that.retractList);
        }

        @Override
        public int hashCode() {
            return Objects.hash(list, retractList);
        }
    }

    @Override
    public ArrayAggAccumulator createAccumulator() {
        final ArrayAggAccumulator acc = new ArrayAggAccumulator();
        acc.list = new ListView<>();
        acc.retractList = new ListView<>();
        return acc;
    }

    @FunctionHint(accumulator = @DataTypeHint(value = "RAW", bridgedTo = ArrayAggAccumulator.class),
            input = @DataTypeHint("ROW<personId STRING, assignedAt BIGINT, ackAt BIGINT>"))
    public void accumulate(ArrayAggAccumulator acc, Row value) throws Exception {
        if (value != null) {
            acc.list.add(value);
        }
    }

    public void retract(ArrayAggAccumulator acc, Row value) throws Exception {
        if (value != null) {
            if (!acc.list.remove(value)) {
                acc.retractList.add(value);
            }
        }
    }

    public void merge(ArrayAggAccumulator acc, Iterable<ArrayAggAccumulator> its)
            throws Exception {
        for (ArrayAggAccumulator otherAcc : its) {
            // merge list of acc and other
            List<Row> buffer = new ArrayList<>();
            for (Row element : acc.list.get()) {
                buffer.add(element);
            }
            for (Row element : otherAcc.list.get()) {
                buffer.add(element);
            }
            // merge retract list of acc and other
            List<Row> retractBuffer = new ArrayList<>();
            for (Row element : acc.retractList.get()) {
                retractBuffer.add(element);
            }
            for (Row element : otherAcc.retractList.get()) {
                retractBuffer.add(element);
            }

            // merge list & retract list
            List<Row> newRetractBuffer = new ArrayList<>();
            for (Row element : retractBuffer) {
                if (!buffer.remove(element)) {
                    newRetractBuffer.add(element);
                }
            }

            // update to acc
            acc.list.clear();
            acc.list.addAll(buffer);
            acc.retractList.clear();
            acc.retractList.addAll(newRetractBuffer);
        }
    }

    @Override
    public Row[] getValue(ArrayAggAccumulator acc) {
        try {
            List<Row> accList = acc.list.getList();
            if (accList == null || accList.isEmpty()) {
                // array_agg returns null rather than an empty array when there are no input rows.
                return null;
            } else {
                return accList.toArray(new Row[accList.size()]);
            }
        } catch (Exception e) {
            throw new FlinkRuntimeException(e);
        }
    }

    public void resetAccumulator(ArrayAggAccumulator acc) {
        acc.list.clear();
        acc.retractList.clear();
    }
}