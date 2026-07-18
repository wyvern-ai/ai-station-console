<template>
  <div class="credentials-page">
    <a-card title="凭据设置">
      <a-tabs default-active-key="git">
        <a-tab-pane key="git" title="Git 仓库">
          <a-space style="margin-bottom: 12px">
            <a-button type="primary" size="small" @click="openGitDrawer()">
              <template #icon><icon-plus /></template>
              新建
            </a-button>
            <a-button size="small" :loading="gitLoading" @click="loadGit">
              <template #icon><icon-refresh /></template>
              刷新
            </a-button>
          </a-space>
          <a-table
            :columns="gitColumns"
            :data="gitList"
            :loading="gitLoading"
            :pagination="false"
            row-key="id"
            size="small"
          >
          <template #gitName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true">
                <span class="copy-text">{{ record.name }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)">
                <template #icon><icon-copy /></template>
              </a-button>
            </div>
          </template>
          <template #gitUrl="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.gitUrl" :mini="true">
                <span class="copy-text">{{ record.gitUrl }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.gitUrl)">
                <template #icon><icon-copy /></template>
              </a-button>
            </div>
          </template>
          <template #auth="{ record }">
            <a-tag v-if="(record.authType || 'HTTPS') === 'SSH'" size="small">SSH</a-tag>
            <a-tag v-else size="small" color="arcoblue">HTTPS</a-tag>
          </template>
            <template #gdef="{ record }">
              <a-switch
                :model-value="!!record.defaultFlag"
                size="small"
                :loading="gitDefaultTogglingId === record.id"
                @change="(v: string | number | boolean) => onGitDefaultToggle(record, Boolean(v))"
              />
            </template>
            <template #actions="{ record }">
              <a-link @click="openGitDrawer(record)">编辑</a-link>
              <a-popconfirm content="确认删除？" @ok="delGit(record.id)">
                <a-link status="danger">删除</a-link>
              </a-popconfirm>
            </template>
          </a-table>
        </a-tab-pane>
        <a-tab-pane key="harbor" title="Harbor 镜像仓">
          <a-space style="margin-bottom: 12px">
            <a-button type="primary" size="small" @click="openHarborDrawer()">
              <template #icon><icon-plus /></template>
              新建
            </a-button>
            <a-button size="small" :loading="harborLoading" @click="loadHarbor">
              <template #icon><icon-refresh /></template>
              刷新
            </a-button>
          </a-space>
          <a-table
            :columns="harborColumns"
            :data="harborList"
            :loading="harborLoading"
            :pagination="false"
            row-key="id"
            size="small"
          >
            <template #harborName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true">
                <span class="copy-text">{{ record.name }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)">
                <template #icon><icon-copy /></template>
              </a-button>
            </div>
          </template>
          <template #harborUrl="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.registryUrl" :mini="true">
                <span class="copy-text">{{ record.registryUrl }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.registryUrl)">
                <template #icon><icon-copy /></template>
              </a-button>
            </div>
          </template>
          <template #hdef="{ record }">
              <a-switch
                :model-value="!!record.defaultFlag"
                size="small"
                :loading="harborDefaultTogglingId === record.id"
                @change="(v: string | number | boolean) => onHarborDefaultToggle(record, Boolean(v))"
              />
            </template>
            <template #hactions="{ record }">
              <a-link @click="openHarborDrawer(record)">编辑</a-link>
              <a-popconfirm content="确认删除？" @ok="delHarbor(record.id)">
                <a-link status="danger">删除</a-link>
              </a-popconfirm>
            </template>
          </a-table>
        </a-tab-pane>

        <!-- ── SSH 主机 Tab ── -->
        <a-tab-pane key="ssh" title="SSH 主机">
          <a-space style="margin-bottom: 12px">
            <a-button type="primary" size="small" @click="openSshDrawer()">
              <template #icon><icon-plus /></template>
              新建
            </a-button>
            <a-button size="small" :loading="sshLoading" @click="loadSsh">
              <template #icon><icon-refresh /></template>
              刷新
            </a-button>
          </a-space>
          <a-table
            :columns="sshColumns"
            :data="sshList"
            :loading="sshLoading"
            :pagination="false"
            row-key="id"
            size="small"
          >
            <template #sshName="{ record }">
              <div class="copy-cell">
                <a-tooltip :content="record.name" :mini="true">
                  <span class="copy-text">{{ record.name }}</span>
                </a-tooltip>
                <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)">
                  <template #icon><icon-copy /></template>
                </a-button>
              </div>
            </template>
            <template #sshHost="{ record }">
              <div class="copy-cell">
                <span class="copy-text">{{ record.host }}:{{ record.port }}</span>
                <a-button class="copy-btn" size="mini" type="text" @click="copyText(`${record.host}:${record.port}`)">
                  <template #icon><icon-copy /></template>
                </a-button>
              </div>
            </template>
            <template #sshAuth="{ record }">
              <a-tag v-if="record.authType === 'PRIVATE_KEY'" size="small">私钥</a-tag>
              <a-tag v-else size="small" color="arcoblue">密码</a-tag>
            </template>
            <template #sshVisibility="{ record }">
              <a-tag v-if="record.visibility === 'SHARED'" color="green" size="small">共享</a-tag>
              <a-tag v-else size="small">私有</a-tag>
            </template>
            <template #sshActions="{ record }">
              <a-link @click="openSshDrawer(record)">编辑</a-link>
              <a-popconfirm content="确认删除？" @ok="delSsh(record.id)">
                <a-link status="danger">删除</a-link>
              </a-popconfirm>
            </template>
          </a-table>
        </a-tab-pane>
      </a-tabs>
    </a-card>

    <!-- ── SSH 凭据抽屉 ── -->
    <a-drawer
      v-model:visible="sshDrawer"
      :title="sshEditId ? '编辑 SSH 凭据' : '新建 SSH 凭据'"
      width="520px"
      unmount-on-close
      @ok="saveSsh"
      :ok-loading="sshSaving"
    >
      <a-form :model="sshForm" layout="vertical">
        <a-form-item label="名称" required extra="同一用户下唯一；节点 SSH 会按名称自动匹配">
          <a-input v-model="sshForm.name" placeholder="如 prod-node-01" />
        </a-form-item>
        <a-form-item label="主机地址" required>
          <a-input v-model="sshForm.host" placeholder="IP 或域名，如 192.168.1.100" />
        </a-form-item>
        <a-form-item label="端口" required>
          <a-input-number v-model="sshForm.port" :min="1" :max="65535" style="width: 120px" />
        </a-form-item>
        <a-form-item label="登录用户名" required>
          <a-input v-model="sshForm.username" placeholder="如 deploy、ubuntu" />
        </a-form-item>
        <a-form-item label="认证方式" required>
          <a-radio-group v-model="sshForm.authType" type="button">
            <a-radio value="PASSWORD">密码</a-radio>
            <a-radio value="PRIVATE_KEY">SSH 私钥</a-radio>
          </a-radio-group>
        </a-form-item>
        <template v-if="sshForm.authType === 'PASSWORD'">
          <a-form-item :label="sshEditId ? '密码（留空表示不修改）' : '密码'" :required="!sshEditId">
            <a-input-password v-model="sshForm.secret" :placeholder="sshEditId ? '不修改请留空' : '必填'" />
          </a-form-item>
        </template>
        <template v-else>
          <a-form-item
            :label="sshEditId ? 'SSH 私钥（留空表示不修改）' : 'SSH 私钥'"
            :required="!sshEditId"
            extra="粘贴 id_rsa / id_ed25519 等私钥全文（PEM 或 OpenSSH 格式）"
          >
            <a-textarea
              v-model="sshForm.secret"
              :auto-size="{ minRows: 5, maxRows: 14 }"
              :placeholder="sshEditId ? '不修改请留空' : '-----BEGIN ... PRIVATE KEY-----'"
            />
          </a-form-item>
          <a-form-item label="私钥口令（可选）">
            <a-input-password v-model="sshForm.passphrase" placeholder="加密私钥时填写" allow-clear />
          </a-form-item>
        </template>
        <a-form-item label="可见范围" extra="私有：仅自己可用；共享：所有用户可选（适合公共运维账号）">
          <a-radio-group v-model="sshForm.visibility" type="button">
            <a-radio value="PRIVATE">私有</a-radio>
            <a-radio value="SHARED">共享</a-radio>
          </a-radio-group>
        </a-form-item>
      </a-form>
    </a-drawer>

    <a-drawer
      v-model:visible="gitDrawer"
      :title="gitEditId ? '编辑 Git 凭据' : '新建 Git 凭据'"
      width="520px"
      unmount-on-close
      @ok="saveGit"
      :ok-loading="gitSaving"
    >
      <a-form :model="gitForm" layout="vertical">
        <a-form-item label="名称" required>
          <a-input v-model="gitForm.name" />
        </a-form-item>
        <a-form-item label="认证方式" required>
          <a-radio-group v-model="gitForm.authType" type="button">
            <a-radio value="HTTPS">HTTPS（Token）</a-radio>
            <a-radio value="SSH">SSH（私钥）</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item label="Git URL" required>
          <a-input
            v-model="gitForm.gitUrl"
            :placeholder="
              gitForm.authType === 'SSH'
                ? 'git@github.com:org/repo.git 或 ssh://git@host/path/repo.git'
                : 'https://github.com/org/repo.git'
            "
          />
        </a-form-item>
        <template v-if="gitForm.authType === 'HTTPS'">
          <a-form-item label="用户名（可选，Token 时常留空或填 oauth2）">
            <a-input v-model="gitForm.username" allow-clear />
          </a-form-item>
          <a-form-item :label="gitEditId ? 'Token（留空表示不修改）' : 'Token / 密码'" :required="!gitEditId">
            <a-input-password v-model="gitForm.token" :placeholder="gitEditId ? '不修改请留空' : '必填'" />
          </a-form-item>
        </template>
        <template v-else>
          <a-form-item
            :label="gitEditId ? 'SSH 私钥 PEM（留空表示不修改）' : 'SSH 私钥'"
            :required="!gitEditId"
            extra="粘贴 id_rsa / id_ed25519 等私钥全文；支持加密私钥时需填写下方口令"
          >
            <a-textarea
              v-model="gitForm.sshPrivateKey"
              :auto-size="{ minRows: 6, maxRows: 16 }"
              :placeholder="gitEditId ? '不修改请留空' : '-----BEGIN ... PRIVATE KEY-----'"
            />
          </a-form-item>
          <a-form-item label="私钥口令（可选）">
            <a-input-password v-model="gitForm.sshPassphrase" placeholder="加密私钥时填写" allow-clear />
          </a-form-item>
        </template>
        <a-form-item label="设为默认 Git 代码源" extra="构建等场景优先选中；同时仅允许一条为默认">
          <a-switch v-model="gitForm.defaultFlag" />
        </a-form-item>
      </a-form>
    </a-drawer>

    <a-drawer
      v-model:visible="harborDrawer"
      :title="harborEditId ? '编辑 Harbor' : '新建 Harbor'"
      width="520px"
      unmount-on-close
      @ok="saveHarbor"
      :ok-loading="harborSaving"
    >
      <a-form :model="harborForm" layout="vertical">
        <a-form-item label="名称" required>
          <a-input v-model="harborForm.name" />
        </a-form-item>
        <a-form-item label="Registry 地址" required extra="如 https://harbor.example.com 或 harbor.example.com:443">
          <a-input v-model="harborForm.registryUrl" />
        </a-form-item>
        <a-form-item label="默认 project / 路径前缀（可选）">
          <a-input v-model="harborForm.defaultProjectPrefix" allow-clear placeholder="如 library 或 team-a" />
        </a-form-item>
        <a-form-item label="用户名" required>
          <a-input v-model="harborForm.username" />
        </a-form-item>
        <a-form-item :label="harborEditId ? '密码（留空表示不修改）' : '密码 / Robot Secret'" :required="!harborEditId">
          <a-input-password v-model="harborForm.password" :placeholder="harborEditId ? '不修改请留空' : '必填'" />
        </a-form-item>
        <a-form-item label="设为默认 Harbor" extra="镜像推送等场景优先选中；同时仅允许一条为默认">
          <a-switch v-model="harborForm.defaultFlag" />
        </a-form-item>
      </a-form>
    </a-drawer>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { Message } from '@arco-design/web-vue'
import { IconPlus, IconRefresh, IconCopy } from '@arco-design/web-vue/es/icon'
import { gitCredentialApi, harborRegistryApi, type GitCredential, type HarborRegistry } from '../../api/imageBuild'
import { sshCredentialApi, type SshCredential } from '../../api/ssh'

const gitLoading = ref(false)
const harborLoading = ref(false)
const gitDefaultTogglingId = ref<number | null>(null)
const harborDefaultTogglingId = ref<number | null>(null)
const gitList = ref<GitCredential[]>([])
const harborList = ref<HarborRegistry[]>([])

const gitDrawer = ref(false)
const gitEditId = ref<number | null>(null)
const gitSaving = ref(false)
const gitForm = reactive({
  name: '',
  gitUrl: '',
  authType: 'HTTPS' as 'HTTPS' | 'SSH',
  username: '',
  token: '',
  sshPrivateKey: '',
  sshPassphrase: '',
  defaultFlag: false,
})

const harborDrawer = ref(false)
const harborEditId = ref<number | null>(null)
const harborSaving = ref(false)
const harborForm = reactive({
  name: '',
  registryUrl: '',
  defaultProjectPrefix: '',
  username: '',
  password: '',
  defaultFlag: false,
})

const gitColumns = [
  { title: '名称', slotName: 'gitName', width: 200 },
  { title: '认证', slotName: 'auth', width: 88 },
  { title: 'URL', slotName: 'gitUrl', ellipsis: true },
  { title: '默认', slotName: 'gdef', width: 88 },
  { title: '操作', slotName: 'actions', width: 120 },
]

const harborColumns = [
  { title: '名称', slotName: 'harborName', width: 200 },
  { title: '地址', slotName: 'harborUrl', ellipsis: true },
  { title: '前缀', dataIndex: 'defaultProjectPrefix', width: 120 },
  { title: '默认', slotName: 'hdef', width: 88 },
  { title: '操作', slotName: 'hactions', width: 120 },
]

async function loadGit() {
  gitLoading.value = true
  try {
    gitList.value = await gitCredentialApi.list()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    gitLoading.value = false
  }
}

async function loadHarbor() {
  harborLoading.value = true
  try {
    harborList.value = await harborRegistryApi.list()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    harborLoading.value = false
  }
}

async function onGitDefaultToggle(record: GitCredential, value: boolean) {
  gitDefaultTogglingId.value = record.id
  try {
    await gitCredentialApi.update(record.id, {
      name: record.name,
      gitUrl: record.gitUrl,
      authType: record.authType || 'HTTPS',
      username: record.username,
      defaultFlag: value,
    })
    Message.success(value ? '已设为默认 Git 代码源' : '已取消默认')
    await loadGit()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    gitDefaultTogglingId.value = null
  }
}

async function onHarborDefaultToggle(record: HarborRegistry, value: boolean) {
  harborDefaultTogglingId.value = record.id
  try {
    await harborRegistryApi.update(record.id, {
      name: record.name,
      registryUrl: record.registryUrl,
      defaultProjectPrefix: record.defaultProjectPrefix,
      username: record.username,
      defaultFlag: value,
    })
    Message.success(value ? '已设为默认 Harbor' : '已取消默认')
    await loadHarbor()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    harborDefaultTogglingId.value = null
  }
}

function openGitDrawer(row?: GitCredential) {
  gitEditId.value = row?.id ?? null
  gitForm.name = row?.name ?? ''
  gitForm.gitUrl = row?.gitUrl ?? ''
  gitForm.authType = (row?.authType === 'SSH' ? 'SSH' : 'HTTPS') as 'HTTPS' | 'SSH'
  gitForm.username = row?.username ?? ''
  gitForm.token = ''
  gitForm.sshPrivateKey = ''
  gitForm.sshPassphrase = ''
  gitForm.defaultFlag = !!row?.defaultFlag
  gitDrawer.value = true
}

async function saveGit() {
  if (!gitForm.name.trim() || !gitForm.gitUrl.trim()) {
    Message.warning('请填写名称与 URL')
    return
  }
  if (gitForm.authType === 'HTTPS') {
    if (!gitEditId.value && !gitForm.token) {
      Message.warning('HTTPS 方式请填写 Token')
      return
    }
  } else {
    if (!gitEditId.value && !gitForm.sshPrivateKey.trim()) {
      Message.warning('SSH 方式请填写私钥')
      return
    }
  }
  gitSaving.value = true
  try {
    if (gitEditId.value) {
      const body: Parameters<typeof gitCredentialApi.update>[1] = {
        name: gitForm.name.trim(),
        gitUrl: gitForm.gitUrl.trim(),
        authType: gitForm.authType,
      }
      if (gitForm.authType === 'HTTPS') {
        body.username = gitForm.username.trim() || undefined
        body.token = gitForm.token || undefined
      } else {
        body.sshPrivateKey = gitForm.sshPrivateKey.trim() || undefined
        if (gitForm.sshPassphrase.trim()) {
          body.sshPassphrase = gitForm.sshPassphrase.trim()
        }
      }
      body.defaultFlag = gitForm.defaultFlag
      await gitCredentialApi.update(gitEditId.value, body)
    } else {
      if (gitForm.authType === 'HTTPS') {
        await gitCredentialApi.create({
          name: gitForm.name.trim(),
          gitUrl: gitForm.gitUrl.trim(),
          authType: 'HTTPS',
          username: gitForm.username.trim() || undefined,
          token: gitForm.token,
          defaultFlag: gitForm.defaultFlag,
        })
      } else {
        await gitCredentialApi.create({
          name: gitForm.name.trim(),
          gitUrl: gitForm.gitUrl.trim(),
          authType: 'SSH',
          sshPrivateKey: gitForm.sshPrivateKey.trim(),
          sshPassphrase: gitForm.sshPassphrase.trim() || undefined,
          defaultFlag: gitForm.defaultFlag,
        })
      }
    }
    Message.success('已保存')
    gitDrawer.value = false
    loadGit()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    gitSaving.value = false
  }
}

async function delGit(id: number) {
  try {
    await gitCredentialApi.delete(id)
    Message.success('已删除')
    loadGit()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  }
}

function openHarborDrawer(row?: HarborRegistry) {
  harborEditId.value = row?.id ?? null
  harborForm.name = row?.name ?? ''
  harborForm.registryUrl = row?.registryUrl ?? ''
  harborForm.defaultProjectPrefix = row?.defaultProjectPrefix ?? ''
  harborForm.username = row?.username ?? ''
  harborForm.password = ''
  harborForm.defaultFlag = !!row?.defaultFlag
  harborDrawer.value = true
}

async function saveHarbor() {
  if (!harborForm.name.trim() || !harborForm.registryUrl.trim() || !harborForm.username.trim()) {
    Message.warning('请填写名称、地址与用户名')
    return
  }
  if (!harborEditId.value && !harborForm.password) {
    Message.warning('请填写密码')
    return
  }
  harborSaving.value = true
  try {
    const body = {
      name: harborForm.name.trim(),
      registryUrl: harborForm.registryUrl.trim(),
      defaultProjectPrefix: harborForm.defaultProjectPrefix.trim() || undefined,
      username: harborForm.username.trim(),
      password: harborForm.password || undefined,
      defaultFlag: harborForm.defaultFlag,
    }
    if (harborEditId.value) {
      await harborRegistryApi.update(harborEditId.value, body)
    } else {
      await harborRegistryApi.create(body)
    }
    Message.success('已保存')
    harborDrawer.value = false
    loadHarbor()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    harborSaving.value = false
  }
}

async function delHarbor(id: number) {
  try {
    await harborRegistryApi.delete(id)
    Message.success('已删除')
    loadHarbor()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  }
}

function copyText(text: string) {
  navigator.clipboard.writeText(text ?? '').then(
    () => Message.success('已复制'),
    () => Message.warning('复制失败，请手动选择'),
  )
}

// ── SSH 主机凭据 ────────────────────────────────────────────────────────────

const sshLoading = ref(false)
const sshList = ref<SshCredential[]>([])
const sshDrawer = ref(false)
const sshEditId = ref<number | null>(null)
const sshSaving = ref(false)
const sshForm = reactive({
  name: '',
  host: '',
  port: 22,
  username: '',
  authType: 'PASSWORD' as 'PASSWORD' | 'PRIVATE_KEY',
  secret: '',
  passphrase: '',
  visibility: 'PRIVATE' as 'PRIVATE' | 'SHARED',
})

const sshColumns = [
  { title: '名称', slotName: 'sshName', width: 160 },
  { title: '主机:端口', slotName: 'sshHost', width: 200 },
  { title: '用户名', dataIndex: 'username', width: 120 },
  { title: '认证', slotName: 'sshAuth', width: 72 },
  { title: '可见范围', slotName: 'sshVisibility', width: 90 },
  { title: '操作', slotName: 'sshActions', width: 120 },
]

async function loadSsh() {
  sshLoading.value = true
  try {
    sshList.value = await sshCredentialApi.list()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    sshLoading.value = false
  }
}

function openSshDrawer(row?: SshCredential) {
  sshEditId.value = row?.id ?? null
  sshForm.name = row?.name ?? ''
  sshForm.host = row?.host ?? ''
  sshForm.port = row?.port ?? 22
  sshForm.username = row?.username ?? ''
  sshForm.authType = (row?.authType === 'PRIVATE_KEY' ? 'PRIVATE_KEY' : 'PASSWORD') as 'PASSWORD' | 'PRIVATE_KEY'
  sshForm.secret = ''
  sshForm.passphrase = ''
  sshForm.visibility = (row?.visibility === 'SHARED' ? 'SHARED' : 'PRIVATE') as 'PRIVATE' | 'SHARED'
  sshDrawer.value = true
}

async function saveSsh() {
  if (!sshForm.name.trim() || !sshForm.host.trim() || !sshForm.username.trim()) {
    Message.warning('请填写名称、主机地址和用户名')
    return
  }
  if (!sshEditId.value && !sshForm.secret) {
    Message.warning(sshForm.authType === 'PASSWORD' ? '请填写密码' : '请填写 SSH 私钥')
    return
  }
  sshSaving.value = true
  try {
    const body = {
      name: sshForm.name.trim(),
      host: sshForm.host.trim(),
      port: sshForm.port,
      username: sshForm.username.trim(),
      authType: sshForm.authType,
      secret: sshForm.secret.trim() || undefined,
      passphrase: sshForm.passphrase.trim() || undefined,
      visibility: sshForm.visibility,
    }
    if (sshEditId.value) {
      await sshCredentialApi.update(sshEditId.value, body)
    } else {
      await sshCredentialApi.create(body)
    }
    Message.success('已保存')
    sshDrawer.value = false
    loadSsh()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    sshSaving.value = false
  }
}

async function delSsh(id: number) {
  try {
    await sshCredentialApi.delete(id)
    Message.success('已删除')
    loadSsh()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  }
}

onMounted(() => {
  loadGit()
  loadHarbor()
  loadSsh()
})
</script>

<style scoped>
.credentials-page {
  padding: 0;
}

.copy-cell {
  display: flex;
  align-items: center;
  gap: 2px;
  overflow: hidden;
}
.copy-text {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.copy-btn {
  flex-shrink: 0;
  opacity: 0;
  transition: opacity 0.15s;
}
.copy-cell:hover .copy-btn {
  opacity: 1;
}
</style>
