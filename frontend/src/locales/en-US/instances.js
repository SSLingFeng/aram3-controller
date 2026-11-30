export default {
  title: 'Instance Management',
  createBtn: 'New Instance',
  importBtn: 'Import Instance',
  columns: {
    code: 'Code',
    port: 'Ports',
    ip: 'IP'
  },
  actions: {
    console: 'Console',
    export: 'Export',
    start: 'Start',
    stop: 'Stop'
  },
  editTitle: 'Edit Instance',
  createTitle: 'New Instance',
  form: {
    code: 'Code',
    bindIp: 'Bind IP',
    gamePort: 'Game Port',
    queryPort: 'Query Port',
    rconHost: 'RCON Host',
    rconPort: 'RCON Port',
    rconPortHint: 'Must not use the reserved ports gamePort +0..+4 (e.g. with game port 2302, ports 2302-2306 are unavailable)',
    rconPassword: 'RCON Password',
    profileName: 'Profile Name',
    extraArgs: 'Custom Launch Arguments',
    codePlaceholder: 'e.g. main-ops',
    bindIpPlaceholder: 'Optional, e.g. 192.0.2.1; leave empty to omit -ip',
    rconHostPlaceholder: '127.0.0.1 or the game server IP',
    rconHostHint: 'The controller connects over UDP; use 127.0.0.1 when the backend runs on the game server. Port and password are synced to <instance>/profiles/BattlEye/BEServer_x64.cfg',
    portFlag: '-port=',
    profileNamePlaceholder: '-name= (optional)',
    extraArgsPlaceholder: 'Appended to the command line, e.g. -filepatching -bandwidthalg=2 -loadmissiontomemory -cpucount=6 -limitfps=75',
    extraArgsHint: 'Split by spaces and appended; -mod/-serverMod are generated automatically from the instance mods'
  },
  msg: {
    saved: 'Saved',
    created: 'Instance created',
    startSubmitted: 'Start task #{id} submitted',
    stopSubmitted: 'Stop task #{id} submitted',
    deleted: 'Deleted',
    exported: 'Instance exported',
    imported: 'Imported instance {code} ({mods} mods, {files} files)'
  },
  deleteWarningPath: 'The instance data directory on disk will also be deleted: {path}',
  rconPasswordNoPerm: 'The "Core Config" permission is required to view or change the RCON password'
}
