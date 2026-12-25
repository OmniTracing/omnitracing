{{- define "omnitracing.name" -}}
{{- default .Chart.Name .Values.nameOverride | trunc 63 | trimSuffix "-" -}}
{{- end -}}

{{- define "omnitracing.labels" -}}
app.kubernetes.io/part-of: omnitracing
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- end -}}
