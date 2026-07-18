<template>
  <div>
    <a-tabs v-model:active-key="subTab" type="card" @change="handleSubTabChange">

      <!-- ── Pods ── -->
      <a-tab-pane key="pods" title="Pods">
        <div class="toolbar">
          <a-select v-model="podNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadPods">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="podSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="podColumns" :data="filteredPods" :loading="podLoading" :pagination="{ pageSize: 20, showTotal: true }" row-key="name">
          <template #podName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #podNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #podNode="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.nodeName" :mini="true"><span class="copy-text">{{ record.nodeName }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.nodeName)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #phase="{ record }">
            <a-badge :status="phaseStatus(record.phase)" :text="record.phase" />
          </template>
          <template #podReady="{ record }">
            <span :style="{ color: podReadyColor(record.ready) }">{{ record.ready }}</span>
          </template>
          <template #podTime="{ record }">{{ formatTime(record.createdAt) }}</template>
          <template #action="{ record }">
            <a-space>
              <a-tooltip content="查看日志"><a-button size="small" type="text" @click="openLogFromPod(record)"><template #icon><icon-file /></template></a-button></a-tooltip>
              <a-tooltip content="打开终端">
                <a-button size="small" type="text" @click="openTermFromPod(record)">
                  <template #icon>
                    <svg class="term-svg-icon" viewBox="0 0 16 16" fill="none" xmlns="http://www.w3.org/2000/svg">
                      <rect x="1.5" y="2.5" width="13" height="11" rx="1.5" stroke="currentColor" stroke-width="1.3"/>
                      <path d="M4 6.5 L7 9 L4 11.5" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/>
                      <line x1="9" y1="11.5" x2="12.5" y2="11.5" stroke="currentColor" stroke-width="1.3" stroke-linecap="round"/>
                    </svg>
                  </template>
                </a-button>
              </a-tooltip>
              <a-tooltip content="编辑 YAML"><a-button size="small" type="text" @click="openYaml('pod', record.namespace, record.name)"><template #icon><icon-code /></template></a-button></a-tooltip>
              <a-popconfirm :content="`删除 Pod ${record.name}？`" ok-text="删除" :ok-button-props="{ status: 'danger' }" @ok="deletePod(record)">
                <a-tooltip content="删除（重启）"><a-button size="small" type="text" status="danger"><template #icon><icon-delete /></template></a-button></a-tooltip>
              </a-popconfirm>
            </a-space>
          </template>
        </a-table>
      </a-tab-pane>

      <!-- ── Deployments ── -->
      <a-tab-pane key="deployments" title="Deployments">
        <div class="toolbar">
          <a-select v-model="deplNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadDeployments">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="deplSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="wlColumns()" :data="filteredDeployments" :loading="deplLoading" :pagination="{ pageSize: 20 }"
          :row-key="(r: Workload) => r.namespace + '/' + r.name">
          <template #wlNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #wlName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
              <a-tag v-if="record.managedByStation" color="blue" size="small" style="flex-shrink:0;margin-left:2px">已纳管</a-tag>
            </div>
          </template>
          <template #wlReplicas="{ record }">
            <span :style="{ color: (record.readyReplicas ?? 0) >= (record.desiredReplicas ?? 0) ? '#00b42a' : '#ff7d00' }">{{ record.readyReplicas ?? 0 }}</span>
            <span style="color:#86909c"> / {{ record.desiredReplicas ?? '-' }}</span>
          </template>
          <template #wlStatus="{ record }"><status-badge :status="record.status" /></template>
          <template #wlImages="{ record }">
            <div v-for="img in record.images" :key="img" class="image-row">
              <a-tooltip :content="img" :mini="true"><span class="image-cell">{{ img }}</span></a-tooltip>
              <a-button class="image-copy-btn" size="mini" type="text" @click="copyText(img)"><template #icon><icon-copy /></template></a-button>
            </div>
            <span v-if="!record.images?.length" style="color:#86909c">-</span>
          </template>
          <template #wlTime="{ record }">{{ formatTime(record.creationTime) }}</template>
          <template #action="{ record }">
            <a-space>
              <a-tooltip content="编辑 YAML"><a-button size="small" type="text" @click="openYaml('deployment', record.namespace, record.name)"><template #icon><icon-code /></template></a-button></a-tooltip>
              <a-popconfirm :content="`删除 Deployment ${record.name}？此操作不可撤销。`" ok-text="删除" :ok-button-props="{ status: 'danger' }" @ok="deleteDeployment(record)">
                <a-tooltip content="删除"><a-button size="small" type="text" status="danger"><template #icon><icon-delete /></template></a-button></a-tooltip>
              </a-popconfirm>
            </a-space>
          </template>
        </a-table>
      </a-tab-pane>

      <!-- ── StatefulSets ── -->
      <a-tab-pane key="statefulsets" title="StatefulSets">
        <div class="toolbar">
          <a-select v-model="stsNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadStatefulSets">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="stsSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="wlColumns()" :data="filteredStatefulSets" :loading="stsLoading" :pagination="{ pageSize: 20 }"
          :row-key="(r: Workload) => r.namespace + '/' + r.name">
          <template #wlNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #wlName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
              <a-tag v-if="record.managedByStation" color="blue" size="small" style="flex-shrink:0;margin-left:2px">已纳管</a-tag>
            </div>
          </template>
          <template #wlReplicas="{ record }">
            <span :style="{ color: (record.readyReplicas ?? 0) >= (record.desiredReplicas ?? 0) ? '#00b42a' : '#ff7d00' }">{{ record.readyReplicas ?? 0 }}</span>
            <span style="color:#86909c"> / {{ record.desiredReplicas ?? '-' }}</span>
          </template>
          <template #wlStatus="{ record }"><status-badge :status="record.status" /></template>
          <template #wlImages="{ record }">
            <div v-for="img in record.images" :key="img" class="image-row">
              <a-tooltip :content="img" :mini="true"><span class="image-cell">{{ img }}</span></a-tooltip>
              <a-button class="image-copy-btn" size="mini" type="text" @click="copyText(img)"><template #icon><icon-copy /></template></a-button>
            </div>
            <span v-if="!record.images?.length" style="color:#86909c">-</span>
          </template>
          <template #wlTime="{ record }">{{ formatTime(record.creationTime) }}</template>
          <template #action="{ record }">
            <a-space>
              <a-tooltip content="编辑 YAML"><a-button size="small" type="text" @click="openYaml('statefulset', record.namespace, record.name)"><template #icon><icon-code /></template></a-button></a-tooltip>
              <a-popconfirm :content="`删除 StatefulSet ${record.name}？此操作不可撤销。`" ok-text="删除" :ok-button-props="{ status: 'danger' }" @ok="deleteStatefulSet(record)">
                <a-tooltip content="删除"><a-button size="small" type="text" status="danger"><template #icon><icon-delete /></template></a-button></a-tooltip>
              </a-popconfirm>
            </a-space>
          </template>
        </a-table>
      </a-tab-pane>

      <!-- ── DaemonSets ── -->
      <a-tab-pane key="daemonsets" title="DaemonSets">
        <div class="toolbar">
          <a-select v-model="dsNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadDaemonSets">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="dsSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="dsColumns" :data="filteredDaemonSets" :loading="dsLoading" :pagination="{ pageSize: 20 }" row-key="name">
          <template #dsName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #dsNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #replicas2="{ record }">
            <span :style="{ color: record.ready >= record.desired && record.desired > 0 ? '#00b42a' : '#ff7d00' }">{{ record.ready }}</span>
            <span style="color:#86909c"> / {{ record.desired }}</span>
          </template>
          <template #status="{ record }">
            <a-badge :status="record.ready >= record.desired && record.desired > 0 ? 'success' : 'warning'" :text="record.status" />
          </template>
          <template #images="{ record }">
            <div v-for="img in record.images" :key="img" class="image-row">
              <a-tooltip :content="img" :mini="true"><span class="image-cell">{{ img }}</span></a-tooltip>
              <a-button class="image-copy-btn" size="mini" type="text" @click="copyText(img)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #dsTime="{ record }">{{ formatTime(record.createdAt) }}</template>
          <template #action="{ record }">
            <a-space>
              <a-tooltip content="编辑 YAML"><a-button size="small" type="text" @click="openYaml('daemonset', record.namespace, record.name)"><template #icon><icon-code /></template></a-button></a-tooltip>
              <a-popconfirm :content="`删除 DaemonSet ${record.name}？此操作不可撤销。`" ok-text="删除" :ok-button-props="{ status: 'danger' }" @ok="deleteDaemonSet(record)">
                <a-tooltip content="删除"><a-button size="small" type="text" status="danger"><template #icon><icon-delete /></template></a-button></a-tooltip>
              </a-popconfirm>
            </a-space>
          </template>
        </a-table>
      </a-tab-pane>

      <!-- ── ReplicaSets ── -->
      <a-tab-pane key="replicasets" title="ReplicaSets">
        <div class="toolbar">
          <a-select v-model="rsNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadReplicaSets">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="rsSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="rsColumns" :data="filteredReplicaSets" :loading="rsLoading" :pagination="{ pageSize: 20 }" row-key="name">
          <template #rsName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #rsNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #rsOwner="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.owner || '-'" :mini="true"><span class="copy-text">{{ record.owner || '-' }}</span></a-tooltip>
              <a-button v-if="record.owner" class="copy-btn" size="mini" type="text" @click="copyText(record.owner)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #rsReplicas="{ record }">
            <span :style="{ color: record.ready >= record.desired ? '#00b42a' : '#ff7d00' }">{{ record.ready }}</span>
            <span style="color:#86909c"> / {{ record.desired }}</span>
          </template>
          <template #rsTime="{ record }">{{ formatTime(record.createdAt) }}</template>
          <template #action="{ record }">
            <a-space>
              <a-tooltip content="编辑 YAML"><a-button size="small" type="text" @click="openYaml('replicaset', record.namespace, record.name)"><template #icon><icon-code /></template></a-button></a-tooltip>
              <a-popconfirm :content="`删除 ReplicaSet ${record.name}？此操作不可撤销。`" ok-text="删除" :ok-button-props="{ status: 'danger' }" @ok="deleteReplicaSet(record)">
                <a-tooltip content="删除"><a-button size="small" type="text" status="danger"><template #icon><icon-delete /></template></a-button></a-tooltip>
              </a-popconfirm>
            </a-space>
          </template>
        </a-table>
      </a-tab-pane>

      <!-- ── Jobs ── -->
      <a-tab-pane key="jobs" title="Jobs">
        <div class="toolbar">
          <a-select v-model="jobNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadJobs">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="jobSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="wlColumns()" :data="filteredJobs" :loading="jobLoading" :pagination="{ pageSize: 20 }"
          :row-key="(r: Workload) => r.namespace + '/' + r.name">
          <template #wlNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #wlName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
              <a-tag v-if="record.managedByStation" color="blue" size="small" style="flex-shrink:0;margin-left:2px">已纳管</a-tag>
            </div>
          </template>
          <template #wlReplicas="{ record }">
            <span style="color:#86909c">完成 {{ record.readyReplicas ?? 0 }} / {{ record.desiredReplicas ?? 1 }}</span>
          </template>
          <template #wlStatus="{ record }"><status-badge :status="record.status" /></template>
          <template #wlImages="{ record }">
            <div v-for="img in record.images" :key="img" class="image-row">
              <a-tooltip :content="img" :mini="true"><span class="image-cell">{{ img }}</span></a-tooltip>
              <a-button class="image-copy-btn" size="mini" type="text" @click="copyText(img)"><template #icon><icon-copy /></template></a-button>
            </div>
            <span v-if="!record.images?.length" style="color:#86909c">-</span>
          </template>
          <template #wlTime="{ record }">{{ formatTime(record.creationTime) }}</template>
          <template #action="{ record }">
            <a-space>
              <a-tooltip content="编辑 YAML"><a-button size="small" type="text" @click="openYaml('job', record.namespace, record.name)"><template #icon><icon-code /></template></a-button></a-tooltip>
              <a-popconfirm :content="`删除 Job ${record.name}？此操作不可撤销。`" ok-text="删除" :ok-button-props="{ status: 'danger' }" @ok="deleteJob(record)">
                <a-tooltip content="删除"><a-button size="small" type="text" status="danger"><template #icon><icon-delete /></template></a-button></a-tooltip>
              </a-popconfirm>
            </a-space>
          </template>
        </a-table>
      </a-tab-pane>

      <!-- ── CronJobs ── -->
      <a-tab-pane key="cronjobs" title="CronJobs">
        <div class="toolbar">
          <a-select v-model="cjNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadCronJobs">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="cjSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="cjColumns" :data="filteredCronJobs" :loading="cjLoading" :pagination="{ pageSize: 20 }" row-key="name">
          <template #cjName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #cjNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #suspend="{ record }">
            <a-tag :color="record.suspend ? 'orange' : 'green'" size="small">{{ record.suspend ? '暂停' : '运行中' }}</a-tag>
          </template>
          <template #cjLastRun="{ record }">{{ formatTime(record.lastRun) }}</template>
          <template #action="{ record }">
            <a-space>
              <a-tooltip content="编辑 YAML"><a-button size="small" type="text" @click="openYaml('cronjob', record.namespace, record.name)"><template #icon><icon-code /></template></a-button></a-tooltip>
              <a-popconfirm :content="`删除 CronJob ${record.name}？此操作不可撤销。`" ok-text="删除" :ok-button-props="{ status: 'danger' }" @ok="deleteCronJob(record)">
                <a-tooltip content="删除"><a-button size="small" type="text" status="danger"><template #icon><icon-delete /></template></a-button></a-tooltip>
              </a-popconfirm>
            </a-space>
          </template>
        </a-table>
      </a-tab-pane>

    </a-tabs>

    <!-- 日志抽屉 -->
    <a-drawer v-model:visible="logDrawerVisible" :title="`日志 — ${logTitle}`" :width="760" :footer="false">
      <a-space direction="vertical" style="width:100%;gap:8px">
        <a-space wrap style="align-items:center">
          <a-select v-model="selectedPod" placeholder="选择 Pod" style="width:260px" :loading="logPodsLoading"
            @change="() => { selectedContainer = currentPodContainers[0] ?? ''; openLogStream() }">
            <a-option v-for="p in logPods" :key="p.name" :value="p.name">
              {{ p.name }}
              <a-tag size="small" :color="p.phase === 'Running' ? 'green' : 'orange'" style="margin-left:4px">{{ p.phase }}</a-tag>
            </a-option>
          </a-select>
          <a-select v-if="currentPodContainers.length > 1" v-model="selectedContainer" placeholder="容器" style="width:160px" @change="openLogStream">
            <a-option v-for="c in currentPodContainers" :key="c" :value="c">{{ c }}</a-option>
          </a-select>
          <a-button v-if="logConnected" status="danger" @click="closeLogStream">停止</a-button>
          <a-button v-else @click="openLogStream"><template #icon><icon-refresh /></template>重新加载</a-button>
          <a-badge :status="logConnected ? 'processing' : 'normal'" :text="logConnected ? '实时' : '已结束'" />
        </a-space>
        <a-space wrap style="align-items:center">
          <a-select v-model="logLevelFilter" placeholder="级别（全部）" multiple allow-clear style="width:220px">
            <a-option value="error"><span class="log-error">ERROR / FATAL</span></a-option>
            <a-option value="warn"><span class="log-warn">WARN</span></a-option>
            <a-option value="info"><span class="log-info">INFO</span></a-option>
            <a-option value="debug"><span class="log-debug">DEBUG</span></a-option>
            <a-option value="trace"><span class="log-trace">TRACE</span></a-option>
          </a-select>
          <a-input-search v-model="logKeyword" placeholder="关键词过滤..." allow-clear style="width:200px" />
          <span style="color:#86909c;font-size:12px;white-space:nowrap">{{ filteredLogLines.length }} / {{ logLines.length }} 行</span>
        </a-space>
        <a-spin :loading="logPodsLoading" style="width:100%">
          <div v-if="logPods.length === 0 && !logPodsLoading" style="color:#86909c;text-align:center;padding:40px 0">暂无 Pod</div>
          <!-- eslint-disable-next-line vue/no-v-html -->
          <pre v-else ref="logBoxRef" class="log-box" v-html="renderedLog" @scroll="handleLogScroll" />
        </a-spin>
      </a-space>
    </a-drawer>

    <!-- 终端抽屉 -->
    <a-drawer
      v-model:visible="termDrawerVisible"
      :title="`终端 — ${termTitle}`"
      :width="760"
      :footer="false"
      @open="onTermDrawerOpen"
    >
      <div class="term-drawer-body">
        <div class="term-drawer-toolbar">
          <a-space>
            <a-select
              v-if="termContainers.length > 1"
              v-model="termContainer"
              placeholder="容器"
              style="width: 200px"
              @change="reconnectTerm"
            >
              <a-option v-for="c in termContainers" :key="c" :value="c">{{ c }}</a-option>
            </a-select>
            <a-tag :color="termWsConnected ? 'green' : 'orangered'" size="small">
              {{ termWsConnected ? '● 已连接' : '○ 未连接' }}
            </a-tag>
          </a-space>
        </div>
        <div ref="termDrawerRef" class="term-drawer-terminal" @click="focusDrawerTerm" />
      </div>
    </a-drawer>

    <!-- YAML 编辑器 -->
    <yaml-editor-modal
      v-model:visible="yamlVisible"
      :title="`编辑 YAML — ${yamlKind}/${yamlNs}/${yamlName}`"
      :kind="yamlKind" :namespace="yamlNs" :name="yamlName"
      @saved="refreshAfterYamlSave"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, nextTick } from 'vue'
import { Message } from '@arco-design/web-vue'
import { IconRefresh, IconFile, IconCopy, IconDelete, IconCode } from '@arco-design/web-vue/es/icon'
import { Terminal } from 'xterm'
import { FitAddon } from 'xterm-addon-fit'
import 'xterm/css/xterm.css'
import { clusterApi, type PodInfo, type DaemonSetInfo, type ReplicaSetInfo, type CronJobInfo } from '../../api/cluster'
import { workloadApi, type Workload, type WorkloadPod } from '../../api/deployment'
import { formatTime } from '../../utils/k8sFormat'
import StatusBadge from '../../components/common/StatusBadge.vue'
import YamlEditorModal from '../../components/common/YamlEditorModal.vue'

defineProps<{ namespaceNames: string[] }>()

// ── 子 Tab ──
const subTab = ref('pods')
function handleSubTabChange(key: string | number) {
  const loaders: Record<string, () => void> = {
    pods: () => { if (!pods.value.length) loadPods() },
    deployments: () => { if (!deployments.value.length) loadDeployments() },
    statefulsets: () => { if (!statefulSets.value.length) loadStatefulSets() },
    daemonsets: () => { if (!daemonSets.value.length) loadDaemonSets() },
    replicasets: () => { if (!replicaSets.value.length) loadReplicaSets() },
    jobs: () => { if (!jobs.value.length) loadJobs() },
    cronjobs: () => { if (!cronJobs.value.length) loadCronJobs() },
  }
  loaders[key as string]?.()
}
function refresh() {
  const map: Record<string, () => void> = {
    pods: loadPods, deployments: loadDeployments, statefulsets: loadStatefulSets,
    daemonsets: loadDaemonSets, replicasets: loadReplicaSets, jobs: loadJobs, cronjobs: loadCronJobs,
  }
  map[subTab.value]?.()
}
defineExpose({ refresh })

// ── Pods ──
const podLoading = ref(false)
const podNs = ref('')
const podSearch = ref('')
const pods = ref<PodInfo[]>([])
const filteredPods = computed(() => {
  const kw = podSearch.value.trim().toLowerCase()
  return kw ? pods.value.filter(r => r.name.toLowerCase().includes(kw)) : pods.value
})
const podColumns = [
  { title: '名称', slotName: 'podName', width: 250 },
  { title: '命名空间', slotName: 'podNs', width: 160 },
  { title: '节点', slotName: 'podNode', width: 145 },
  { title: '状态', slotName: 'phase', width: 110 },
  { title: '就绪/期望', slotName: 'podReady', width: 90 },
  { title: '重启', dataIndex: 'restarts', width: 60 },
  { title: '创建时间', slotName: 'podTime', width: 180 },
  { title: '操作', slotName: 'action', width: 140, fixed: 'right' },
]
function phaseStatus(phase: string) {
  if (phase === 'Running') return 'success'
  if (phase === 'Pending') return 'warning'
  if (phase === 'Succeeded') return 'success'
  return 'danger'
}
function podReadyColor(ready: string) {
  const [r, t] = ready.split('/').map(Number)
  return !isNaN(r) && !isNaN(t) && r >= t && t > 0 ? '#00b42a' : '#ff7d00'
}
async function loadPods() {
  podLoading.value = true
  try { pods.value = await clusterApi.listPods(podNs.value || undefined) as PodInfo[] }
  catch (e: unknown) { Message.error('加载 Pod 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { podLoading.value = false }
}
async function deletePod(record: PodInfo) {
  try {
    await clusterApi.deletePod(record.namespace, record.name)
    Message.success(`Pod ${record.name} 已删除`)
    loadPods()
  } catch (e: unknown) { Message.error('删除失败: ' + (e instanceof Error ? e.message : String(e))) }
}
async function deleteDeployment(record: Workload) {
  try {
    await clusterApi.deleteDeployment(record.namespace, record.name)
    Message.success(`Deployment ${record.name} 已删除`)
    loadDeployments()
  } catch (e: unknown) { Message.error('删除失败: ' + (e instanceof Error ? e.message : String(e))) }
}
async function deleteStatefulSet(record: Workload) {
  try {
    await clusterApi.deleteStatefulSet(record.namespace, record.name)
    Message.success(`StatefulSet ${record.name} 已删除`)
    loadStatefulSets()
  } catch (e: unknown) { Message.error('删除失败: ' + (e instanceof Error ? e.message : String(e))) }
}
async function deleteDaemonSet(record: DaemonSetInfo) {
  try {
    await clusterApi.deleteDaemonSet(record.namespace, record.name)
    Message.success(`DaemonSet ${record.name} 已删除`)
    loadDaemonSets()
  } catch (e: unknown) { Message.error('删除失败: ' + (e instanceof Error ? e.message : String(e))) }
}
async function deleteReplicaSet(record: ReplicaSetInfo) {
  try {
    await clusterApi.deleteReplicaSet(record.namespace, record.name)
    Message.success(`ReplicaSet ${record.name} 已删除`)
    loadReplicaSets()
  } catch (e: unknown) { Message.error('删除失败: ' + (e instanceof Error ? e.message : String(e))) }
}
async function deleteJob(record: Workload) {
  try {
    await clusterApi.deleteJob(record.namespace, record.name)
    Message.success(`Job ${record.name} 已删除`)
    loadJobs()
  } catch (e: unknown) { Message.error('删除失败: ' + (e instanceof Error ? e.message : String(e))) }
}
async function deleteCronJob(record: CronJobInfo) {
  try {
    await clusterApi.deleteCronJob(record.namespace, record.name)
    Message.success(`CronJob ${record.name} 已删除`)
    loadCronJobs()
  } catch (e: unknown) { Message.error('删除失败: ' + (e instanceof Error ? e.message : String(e))) }
}

// ── Deployments / StatefulSets / Jobs (复用 workloadApi) ──
const deplLoading = ref(false); const deplNs = ref(''); const deplSearch = ref(''); const deployments = ref<Workload[]>([])
const stsLoading = ref(false); const stsNs = ref(''); const stsSearch = ref(''); const statefulSets = ref<Workload[]>([])
const jobLoading = ref(false); const jobNs = ref(''); const jobSearch = ref(''); const jobs = ref<Workload[]>([])

const filteredDeployments = computed(() => filterBySearch(deployments.value, deplSearch.value))
const filteredStatefulSets = computed(() => filterBySearch(statefulSets.value, stsSearch.value))
const filteredJobs = computed(() => filterBySearch(jobs.value, jobSearch.value))

function filterBySearch(arr: Workload[], kw: string) {
  const k = kw.trim().toLowerCase()
  return k ? arr.filter(r => r.name.toLowerCase().includes(k)) : arr
}

function wlColumns() {
  return [
    { title: '名称', slotName: 'wlName', width: 250, ellipsis: true },
    { title: '命名空间', slotName: 'wlNs', width: 170 },
    { title: '就绪/期望', slotName: 'wlReplicas', width: 100 },
    { title: '状态', slotName: 'wlStatus', width: 110 },
    { title: '镜像', slotName: 'wlImages' },
    { title: '创建时间', slotName: 'wlTime', width: 180 },
    { title: '操作', slotName: 'action', width: 100, fixed: 'right' },
  ]
}

async function loadDeployments() {
  deplLoading.value = true
  try {
    const all = await workloadApi.list(deplNs.value || undefined)
    deployments.value = all.filter(w => w.kind === 'Deployment')
  } catch (e: unknown) { Message.error('加载 Deployment 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { deplLoading.value = false }
}
async function loadStatefulSets() {
  stsLoading.value = true
  try {
    const all = await workloadApi.list(stsNs.value || undefined)
    statefulSets.value = all.filter(w => w.kind === 'StatefulSet')
  } catch (e: unknown) { Message.error('加载 StatefulSet 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { stsLoading.value = false }
}
async function loadJobs() {
  jobLoading.value = true
  try {
    const all = await workloadApi.list(jobNs.value || undefined)
    jobs.value = all.filter(w => w.kind === 'Job')
  } catch (e: unknown) { Message.error('加载 Job 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { jobLoading.value = false }
}

// ── DaemonSets ──
const dsLoading = ref(false); const dsNs = ref(''); const dsSearch = ref(''); const daemonSets = ref<DaemonSetInfo[]>([])
const filteredDaemonSets = computed(() => {
  const kw = dsSearch.value.trim().toLowerCase()
  return kw ? daemonSets.value.filter(r => r.name.toLowerCase().includes(kw)) : daemonSets.value
})
const dsColumns = [
  { title: '名称', slotName: 'dsName', width: 220 },
  { title: '命名空间', slotName: 'dsNs', width: 170 },
  { title: '就绪/期望', slotName: 'replicas2', width: 100 },
  { title: '状态', slotName: 'status', width: 100 },
  { title: '镜像', slotName: 'images' },
  { title: '创建时间', slotName: 'dsTime', width: 180 },
  { title: '操作', slotName: 'action', width: 100, fixed: 'right' },
]
async function loadDaemonSets() {
  dsLoading.value = true
  try { daemonSets.value = await clusterApi.listDaemonSets(dsNs.value || undefined) as DaemonSetInfo[] }
  catch (e: unknown) { Message.error('加载 DaemonSet 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { dsLoading.value = false }
}

// ── ReplicaSets ──
const rsLoading = ref(false); const rsNs = ref(''); const rsSearch = ref(''); const replicaSets = ref<ReplicaSetInfo[]>([])
const filteredReplicaSets = computed(() => {
  const kw = rsSearch.value.trim().toLowerCase()
  return kw ? replicaSets.value.filter(r => r.name.toLowerCase().includes(kw)) : replicaSets.value
})
const rsColumns = [
  { title: '名称', slotName: 'rsName', width: 220 },
  { title: '命名空间', slotName: 'rsNs', width: 170 },
  { title: '就绪/期望', slotName: 'rsReplicas', width: 100 },
  { title: '所属 Deployment', slotName: 'rsOwner', width: 190 },
  { title: '创建时间', slotName: 'rsTime', width: 180 },
  { title: '操作', slotName: 'action', width: 100, fixed: 'right' },
]
async function loadReplicaSets() {
  rsLoading.value = true
  try { replicaSets.value = await clusterApi.listReplicaSets(rsNs.value || undefined) as ReplicaSetInfo[] }
  catch (e: unknown) { Message.error('加载 ReplicaSet 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { rsLoading.value = false }
}

// ── CronJobs ──
const cjLoading = ref(false); const cjNs = ref(''); const cjSearch = ref(''); const cronJobs = ref<CronJobInfo[]>([])
const filteredCronJobs = computed(() => {
  const kw = cjSearch.value.trim().toLowerCase()
  return kw ? cronJobs.value.filter(r => r.name.toLowerCase().includes(kw)) : cronJobs.value
})
const cjColumns = [
  { title: '名称', slotName: 'cjName', width: 220 },
  { title: '命名空间', slotName: 'cjNs', width: 170 },
  { title: '调度', dataIndex: 'schedule', width: 160 },
  { title: '状态', slotName: 'suspend', width: 90 },
  { title: '活跃', dataIndex: 'active', width: 60 },
  { title: '上次运行', slotName: 'cjLastRun', width: 180 },
  { title: '操作', slotName: 'action', width: 100, fixed: 'right' },
]
async function loadCronJobs() {
  cjLoading.value = true
  try { cronJobs.value = await clusterApi.listCronJobs(cjNs.value || undefined) as CronJobInfo[] }
  catch (e: unknown) { Message.error('加载 CronJob 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { cjLoading.value = false }
}

// ── YAML 编辑 ──
const yamlVisible = ref(false)
const yamlKind = ref(''); const yamlNs = ref(''); const yamlName = ref('')
function openYaml(kind: string, ns: string, name: string) {
  yamlKind.value = kind; yamlNs.value = ns; yamlName.value = name; yamlVisible.value = true
}
function refreshAfterYamlSave() { refresh() }

// ── 日志抽屉 ──
const LOG_MAX_LINES = 10000
const logDrawerVisible = ref(false)
const logTitle = ref('')
const logPods = ref<WorkloadPod[]>([])
const logPodsLoading = ref(false)
const selectedPod = ref('')
const selectedContainer = ref('')
const logLines = ref<string[]>([])
const logConnected = ref(false)
const logBoxRef = ref<HTMLElement | null>(null)
const logLevelFilter = ref<string[]>([])
const logKeyword = ref('')
const autoScroll = ref(true)
let logEventSource: EventSource | null = null
let logStreamNamespace = ''

const currentPodContainers = computed(() => logPods.value.find(p => p.name === selectedPod.value)?.containers ?? [])

function detectLevel(line: string) {
  const u = line.toUpperCase()
  if (u.includes('ERROR') || u.includes('FATAL') || u.includes('EXCEPTION')) return 'error'
  if (u.includes('WARN')) return 'warn'
  if (u.includes(' INFO') || u.includes('[INFO]')) return 'info'
  if (u.includes('DEBUG')) return 'debug'
  if (u.includes('TRACE')) return 'trace'
  return ''
}
function escapeHtml(s: string) { return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;') }
function highlightKeyword(esc: string, kw: string) {
  if (!kw) return esc
  return esc.replace(new RegExp(escapeHtml(kw).replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), 'gi'), m => `<mark>${m}</mark>`)
}
const filteredLogLines = computed(() => {
  const kw = logKeyword.value.trim().toLowerCase()
  const levels = logLevelFilter.value
  return logLines.value.filter(line =>
    (!kw || line.toLowerCase().includes(kw)) &&
    (levels.length === 0 || levels.includes(detectLevel(line)))
  )
})
const renderedLog = computed(() => {
  if (!filteredLogLines.value.length) return '<span class="log-empty">（暂无匹配的日志行）</span>'
  const kw = logKeyword.value.trim()
  return filteredLogLines.value.map(line => {
    const lv = detectLevel(line)
    return `<span${lv ? ` class="log-${lv}"` : ''}>${highlightKeyword(escapeHtml(line), kw)}</span>`
  }).join('\n')
})
function closeLogStream() { logEventSource?.close(); logEventSource = null; logConnected.value = false }
function openLogStream() {
  closeLogStream()
  if (!selectedPod.value) return
  logLines.value = []; autoScroll.value = true
  const params = new URLSearchParams({ namespace: logStreamNamespace, pod: selectedPod.value, tail: '300' })
  if (selectedContainer.value) params.set('container', selectedContainer.value)
  const es = new EventSource(`/api/v1/workloads/pods/logs/stream?${params}`)
  logEventSource = es; logConnected.value = true
  es.onmessage = (e) => {
    logLines.value.push(e.data)
    if (logLines.value.length > LOG_MAX_LINES) logLines.value.splice(0, logLines.value.length - LOG_MAX_LINES)
    if (autoScroll.value) nextTick(() => { if (logBoxRef.value) logBoxRef.value.scrollTop = logBoxRef.value.scrollHeight })
  }
  es.onerror = () => { logConnected.value = false }
}
function handleLogScroll() {
  if (!logBoxRef.value) return
  autoScroll.value = logBoxRef.value.scrollHeight - logBoxRef.value.scrollTop - logBoxRef.value.clientHeight < 40
}


async function openLogFromPod(record: PodInfo) {
  logTitle.value = record.name
  logStreamNamespace = record.namespace
  logLines.value = []; logLevelFilter.value = []; logKeyword.value = ''
  selectedContainer.value = record.containers[0] ?? ''
  logPods.value = [{ name: record.name, phase: record.phase, containers: record.containers }]
  selectedPod.value = record.name
  logDrawerVisible.value = true
  openLogStream()
}

async function copyText(text: string) {
  try { await navigator.clipboard.writeText(text); Message.success('已复制') }
  catch { Message.error('复制失败') }
}

watch(logDrawerVisible, v => { if (!v) closeLogStream() })

// ── 终端抽屉 ──────────────────────────────────────────────────────────────────
const termDrawerVisible = ref(false)
const termTitle = ref('')
const termNamespace = ref('')
const termPod = ref('')
const termContainers = ref<string[]>([])
const termContainer = ref('')
const termWsConnected = ref(false)
const termDrawerRef = ref<HTMLElement | null>(null)

let termWs: WebSocket | null = null
let termTerm: Terminal | null = null
let termFitAddon: FitAddon | null = null
let termResizeObserver: ResizeObserver | null = null

function focusDrawerTerm() {
  const ta = termDrawerRef.value?.querySelector<HTMLTextAreaElement>('.xterm-helper-textarea')
  if (ta) ta.focus({ preventScroll: true })
  else termTerm?.focus()
}

function initDrawerTerminal() {
  if (!termDrawerRef.value || termTerm) return
  termTerm = new Terminal({
    cursorBlink: true,
    cursorStyle: 'bar',
    cursorInactiveStyle: 'bar',
    fontSize: 13,
    fontFamily: "'Cascadia Code', 'Consolas', 'Menlo', monospace",
    theme: { background: '#0d1117', foreground: '#e6edf3', cursor: '#58a6ff' },
    scrollback: 2000,
  })
  termFitAddon = new FitAddon()
  termTerm.loadAddon(termFitAddon)
  termTerm.open(termDrawerRef.value)
  requestAnimationFrame(() => {
    termFitAddon?.fit()
    focusDrawerTerm()
  })
  termTerm.onData((data) => {
    if (termWs && termWs.readyState === WebSocket.OPEN) termWs.send(data)
  })
  termResizeObserver = new ResizeObserver(() => {
    if (!termFitAddon || !termTerm) return
    termFitAddon.fit()
    if (termWs && termWs.readyState === WebSocket.OPEN) {
      termWs.send(`RESIZE:${termTerm.cols}:${termTerm.rows}`)
    }
  })
  termResizeObserver.observe(termDrawerRef.value)
}

function connectDrawerExec() {
  if (!termPod.value || !termNamespace.value) return
  disconnectDrawerExec()
  const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
  const containerParam = termContainer.value
    ? `?container=${encodeURIComponent(termContainer.value)}` : ''
  const url = `${protocol}://${location.host}/ws/exec/${termNamespace.value}/${termPod.value}${containerParam}`
  termWs = new WebSocket(url)
  termWs.onopen = async () => {
    termWsConnected.value = true
    if (termTerm && termWs) termWs.send(`RESIZE:${termTerm.cols}:${termTerm.rows}`)
    await nextTick()
    focusDrawerTerm()
  }
  termWs.onmessage = (e) => { termTerm?.write(e.data as string) }
  termWs.onclose = () => {
    termWsConnected.value = false
    termTerm?.write('\r\n\x1b[33m[连接已断开]\x1b[0m\r\n')
  }
  termWs.onerror = () => {
    termWsConnected.value = false
    termTerm?.write('\r\n\x1b[31m[连接异常]\x1b[0m\r\n')
    if (termWs) { termWs.onclose = null; termWs.close(); termWs = null }
  }
}

function disconnectDrawerExec() {
  if (termWs) {
    termWs.onclose = null
    termWs.onerror = null
    termWs.close()
    termWs = null
  }
  termWsConnected.value = false
}

function reconnectTerm() {
  disconnectDrawerExec()
  termTerm?.reset()
  connectDrawerExec()
}

async function onTermDrawerOpen() {
  await nextTick()
  initDrawerTerminal()
  connectDrawerExec()
}

function openTermFromPod(record: PodInfo) {
  // 关闭旧连接再重开
  disconnectDrawerExec()
  termResizeObserver?.disconnect(); termResizeObserver = null
  termTerm?.dispose(); termTerm = null; termFitAddon = null

  termTitle.value = record.name
  termNamespace.value = record.namespace
  termPod.value = record.name
  termContainers.value = record.containers ?? []
  termContainer.value = termContainers.value[0] ?? ''
  termDrawerVisible.value = true
}

watch(termDrawerVisible, v => {
  if (!v) {
    disconnectDrawerExec()
    termResizeObserver?.disconnect(); termResizeObserver = null
    termTerm?.dispose(); termTerm = null; termFitAddon = null
  }
})

// 初始加载
loadPods()
</script>

<style scoped>
.toolbar { margin-bottom: 12px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.copy-cell { display: flex; align-items: center; gap: 2px; min-width: 0; overflow: hidden; }
.copy-text { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex: 1; min-width: 0; cursor: default; }
.copy-btn { flex-shrink: 0; opacity: 0; transition: opacity 0.15s; }
.copy-cell:hover .copy-btn { opacity: 1; }
.image-row { display: flex; align-items: center; gap: 4px; min-width: 0; }
.image-cell { font-size: 12px; color: #4e5969; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; flex: 1; min-width: 0; cursor: default; }
.image-copy-btn { flex-shrink: 0; opacity: 0; transition: opacity 0.15s; }
.image-row:hover .image-copy-btn { opacity: 1; }
.log-box { background: #1a1a2e; color: #e0e0e0; font-family: 'Consolas','Monaco',monospace; font-size: 12px; line-height: 1.6; padding: 12px 16px; border-radius: 6px; overflow: auto; max-height: calc(100vh - 280px); white-space: pre-wrap; word-break: break-all; margin: 0; }
.log-box :deep(.log-error) { color: #ff6b6b; } .log-box :deep(.log-warn) { color: #ffa94d; }
.log-box :deep(.log-info) { color: #74c0fc; } .log-box :deep(.log-debug) { color: #a9e34b; }
.log-box :deep(.log-trace) { color: #868e96; } .log-box :deep(.log-empty) { color: #868e96; }
.log-box :deep(mark) { background: #ffd43b; color: #1a1a2e; border-radius: 2px; padding: 0 1px; }
.log-error { color: #ff6b6b; } .log-warn { color: #ffa94d; }
.log-info { color: #74c0fc; } .log-debug { color: #a9e34b; } .log-trace { color: #868e96; }

/* ── 终端抽屉 ── */
.term-svg-icon { width: 14px; height: 14px; display: block; }

.term-drawer-body {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 8px;
}

.term-drawer-toolbar {
  flex-shrink: 0;
}

.term-drawer-terminal {
  flex: 1;
  min-height: 400px;
  background: #0d1117;
  border-radius: 4px;
  overflow: hidden;
  position: relative;
}

.term-drawer-terminal :deep(.xterm) { height: 100%; }
.term-drawer-terminal :deep(.xterm-viewport) { height: 100% !important; }

.term-drawer-terminal :deep(.xterm-viewport)::-webkit-scrollbar { width: 5px; }
.term-drawer-terminal :deep(.xterm-viewport)::-webkit-scrollbar-track { background: transparent; }
.term-drawer-terminal :deep(.xterm-viewport)::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.22);
  border-radius: 3px;
}
.term-drawer-terminal :deep(.xterm-viewport)::-webkit-scrollbar-thumb:hover {
  background: rgba(255, 255, 255, 0.40);
}

.term-drawer-terminal :deep(.xterm-cursor-blink) {
  animation: drawer-term-blink 1s step-start 0s infinite !important;
  animation-play-state: running !important;
}
@keyframes drawer-term-blink { 50% { opacity: 0; } }
</style>
