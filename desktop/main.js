const { app, BrowserWindow, ipcMain, shell } = require('electron');
const path = require('path');

const TARGET_URL = 'https://couchloop.co.uk';

let mainWindow = null;
let splashWindow = null;
let hasShownMain = false;

function createSplashWindow() {
  splashWindow = new BrowserWindow({
    width: 380,
    height: 420,
    frame: false,
    resizable: false,
    center: true,
    backgroundColor: '#363636',
    icon: path.join(__dirname, 'build', 'icon.png'),
    webPreferences: {
      contextIsolation: true,
      nodeIntegration: false,
    },
  });

  splashWindow.loadFile(path.join(__dirname, 'splash.html'));
  splashWindow.on('closed', () => {
    splashWindow = null;
  });
}

function showMainWindow() {
  if (splashWindow && !splashWindow.isDestroyed()) {
    splashWindow.close();
  }
  if (mainWindow && !mainWindow.isDestroyed() && !mainWindow.isVisible()) {
    mainWindow.show();
  }
  hasShownMain = true;
}

function createMainWindow() {
  mainWindow = new BrowserWindow({
    width: 1120,
    height: 760,
    minWidth: 380,
    minHeight: 540,
    show: false,
    title: 'CouchLoop',
    backgroundColor: '#363636',
    autoHideMenuBar: true,
    icon: path.join(__dirname, 'build', 'icon.png'),
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
    },
  });

  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('http://') || url.startsWith('https://')) {
      mainWindow.loadURL(url);
    } else {
      shell.openExternal(url).catch(() => {});
    }
    return { action: 'deny' };
  });

  mainWindow.webContents.on('will-navigate', (event, url) => {
    if (!url.startsWith('http://') && !url.startsWith('https://') && !url.startsWith('file://')) {
      event.preventDefault();
      shell.openExternal(url).catch(() => {});
    }
  });

  mainWindow.webContents.on('did-finish-load', () => {
    const current = mainWindow.webContents.getURL();
    if (current.startsWith('http')) {
      showMainWindow();
    }
  });

  mainWindow.webContents.on(
    'did-fail-load',
    (_event, errorCode, _errorDescription, _validatedURL, isMainFrame) => {
      if (isMainFrame && errorCode !== -3) {
        showMainWindow();
        mainWindow.loadFile(path.join(__dirname, 'offline.html'));
      }
    }
  );

  mainWindow.on('closed', () => {
    mainWindow = null;
    if (splashWindow && !splashWindow.isDestroyed()) {
      splashWindow.close();
    }
  });

  mainWindow.loadURL(TARGET_URL);
}

ipcMain.on('couchloop:retry', () => {
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.loadURL(TARGET_URL);
  }
});

ipcMain.on('couchloop:open-external', () => {
  shell.openExternal(TARGET_URL).catch(() => {});
});

app.whenReady().then(() => {
  createSplashWindow();
  createMainWindow();

  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) {
      hasShownMain = false;
      createSplashWindow();
      createMainWindow();
    } else if (mainWindow && hasShownMain) {
      mainWindow.show();
    }
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') {
    app.quit();
  }
});
