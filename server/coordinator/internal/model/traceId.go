package model

import "go.opentelemetry.io/collector/pdata/pcommon"

func TransformBytesToTraceId(bytes [][]byte) []pcommon.TraceID {
	var traceIds = make([]pcommon.TraceID, len(bytes))
	for i, id := range bytes {
		traceIds[i] = pcommon.TraceID(id)
	}
	return traceIds
}

func TransformTraceIdToBytes(traceIds []pcommon.TraceID) [][]byte {
	var bytes = make([][]byte, len(traceIds))
	for i, traceId := range traceIds {
		bytes[i] = traceId[:]
	}
	return bytes
}
