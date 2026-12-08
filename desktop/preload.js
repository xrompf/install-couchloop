const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('couchloop', {
  retry: () => ipcRenderer.send('couchloop:retry'),
  openExternal: () => ipcRenderer.send('couchloop:open-external'),
});
