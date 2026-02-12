{{/*
Common helper templates for FinTech Platform
*/}}

{{/* Expand the name of the chart */}}
{{- define "fintech-platform.name" -}}
{{- default .Chart.Name .Values.nameOverride | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/* Create a default fully qualified app name */}}
{{- define "fintech-platform.fullname" -}}
{{- if .Values.fullnameOverride }}
{{- .Values.fullnameOverride | trunc 63 | trimSuffix "-" }}
{{- else }}
{{- $name := default .Chart.Name .Values.nameOverride }}
{{- if contains $name .Release.Name }}
{{- .Release.Name | trunc 63 | trimSuffix "-" }}
{{- else }}
{{- printf "%s-%s" .Release.Name $name | trunc 63 | trimSuffix "-" }}
{{- end }}
{{- end }}
{{- end }}

{{/* Create chart name and version */}}
{{- define "fintech-platform.chart" -}}
{{- printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/* Common labels */}}
{{- define "fintech-platform.labels" -}}
helm.sh/chart: {{ include "fintech-platform.chart" . }}
{{ include "fintech-platform.selectorLabels" . }}
{{- if .Chart.AppVersion }}
app.kubernetes.io/version: {{ .Chart.AppVersion | quote }}
{{- end }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- end }}

{{/* Selector labels */}}
{{- define "fintech-platform.selectorLabels" -}}
app.kubernetes.io/name: {{ include "fintech-platform.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end }}

{{/* Service account name */}}
{{- define "fintech-platform.serviceAccountName" -}}
{{- if .Values.serviceAccount.create }}
{{- default (include "fintech-platform.fullname" .) .Values.serviceAccount.name }}
{{- else }}
{{- default "default" .Values.serviceAccount.name }}
{{- end }}
{{- end }}

{{/* Image tag */}}
{{- define "fintech-platform.imageTag" -}}
{{- .Values.global.image.tag | default "latest" }}
{{- end }}

{{/* Common environment variables */}}
{{- define "fintech-platform.commonEnv" -}}
- name: SPRING_PROFILES_ACTIVE
  value: {{ .Values.global.environment | quote }}
- name: JAVA_OPTS
  value: "-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+UseG1GC"
- name: MANAGEMENT_SERVER_PORT
  value: "8081"
{{- end }}

{{/* Common security context */}}
{{- define "fintech-platform.securityContext" -}}
runAsNonRoot: true
runAsUser: 1000
runAsGroup: 1000
fsGroup: 1000
seccompProfile:
  type: RuntimeDefault
{{- end }}

{{/* Common container security context */}}
{{- define "fintech-platform.containerSecurityContext" -}}
allowPrivilegeEscalation: false
readOnlyRootFilesystem: true
runAsNonRoot: true
runAsUser: 1000
capabilities:
  drop:
    - ALL
{{- end }}
