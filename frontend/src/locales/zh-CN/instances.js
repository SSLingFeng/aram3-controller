export default {
  title: '实例管理',
  createBtn: '新建实例',
  importBtn: '导入实例',
  columns: {
    code: 'Code',
    port: '端口',
    ip: 'IP'
  },
  actions: {
    console: '控制台',
    export: '导出',
    start: '启动',
    stop: '停止'
  },
  editTitle: '编辑实例',
  createTitle: '新建实例',
  form: {
    code: 'Code',
    bindIp: '绑定 IP',
    gamePort: '游戏端口',
    queryPort: '查询端口',
    rconHost: 'RCON 地址',
    rconPort: 'RCON 端口',
    rconPortHint: '不能使用游戏端口 +0~+4 的保留端口（如游戏端口 2302 时，2302-2306 不可用）',
    rconPassword: 'RCON 密码',
    profileName: 'Profile 名',
    extraArgs: '自定义启动参数',
    codePlaceholder: '如 main-ops',
    bindIpPlaceholder: '非必填，如 192.0.2.1；不填则不加 -ip',
    rconHostPlaceholder: '127.0.0.1 或游戏服务器 IP',
    rconHostHint: '控制端通过 UDP 连接该地址；后端与游戏服务器同机时用 127.0.0.1。端口和密码会同步写入 实例/profiles/BattlEye/BEServer_x64.cfg',
    portFlag: '-port=',
    profileNamePlaceholder: '-name= ；可选',
    extraArgsPlaceholder: '追加到命令行，例如：-filepatching -bandwidthalg=2 -loadmissiontomemory -cpucount=6 -limitfps=75',
    extraArgsHint: '按空格拆分追加；-mod/-serverMod 由系统按实例模组自动生成'
  },
  msg: {
    saved: '已保存',
    created: '实例已创建',
    startSubmitted: '已提交启动任务 #{id}',
    stopSubmitted: '已提交停止任务 #{id}',
    deleted: '已删除',
    exported: '实例已导出',
    imported: '已导入实例 {code}（{mods} 个模组，{files} 个文件）'
  },
  deleteWarningPath: '将同时删除磁盘上的实例数据目录：{path}',
  rconPasswordNoPerm: '需要「核心配置」权限才能查看或修改 RCON 密码'
}
