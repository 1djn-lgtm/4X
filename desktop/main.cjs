const { app, BrowserWindow, Menu, shell } = require("electron");
const path = require("node:path");
const { pathToFileURL } = require("node:url");

let mainWindow;

function clickRenderer(selector) {
  if (!mainWindow || mainWindow.isDestroyed()) return;
  mainWindow.webContents.executeJavaScript(
    'document.querySelector(' + JSON.stringify(selector) + ')?.click();'
  ).catch(() => {});
}

function createMenu() {
  const template = [
    {
      label: "Game",
      submenu: [
        { label: "New campaign", accelerator: "CmdOrCtrl+N", click: () => clickRenderer('[data-action="new-game"]') },
        { label: "End turn", accelerator: "CmdOrCtrl+Enter", click: () => clickRenderer('[data-action="end-turn"]') },
        { type: "separator" },
        { label: "Export save", accelerator: "CmdOrCtrl+E", click: () => clickRenderer('[data-action="save-export"]') },
        { label: "Settings", accelerator: "CmdOrCtrl+,", click: () => clickRenderer('[data-action="settings"]') },
        { type: "separator" },
        { role: "quit" }
      ]
    },
    {
      label: "Edit",
      submenu: [
        { role: "undo" }, { role: "redo" }, { type: "separator" },
        { role: "cut" }, { role: "copy" }, { role: "paste" }, { role: "selectAll" }
      ]
    },
    {
      label: "View",
      submenu: [
        { role: "reload" },
        { role: "resetZoom" },
        { role: "zoomIn" },
        { role: "zoomOut" },
        { type: "separator" },
        { role: "togglefullscreen" }
      ]
    },
    {
      label: "Help",
      submenu: [
        {
          label: "Keyboard shortcuts",
          click: () => {
            if (mainWindow && !mainWindow.isDestroyed()) {
              mainWindow.webContents.executeJavaScript(
                'window.alert("WASD / arrows — move\\nSpace / Enter — end turn\\n1–5 — switch panels\\nEscape — settings");'
              ).catch(() => {});
            }
          }
        },
        {
          label: "Empire: Rise on GitHub",
          click: () => shell.openExternal("https://github.com/1djn-lgtm/4X")
        }
      ]
    }
  ];
  Menu.setApplicationMenu(Menu.buildFromTemplate(template));
}

function createWindow() {
  const indexPath = app.isPackaged
    ? path.join(process.resourcesPath, "web", "index.html")
    : path.join(__dirname, "..", "web", "index.html");

  mainWindow = new BrowserWindow({
    width: 1440,
    height: 920,
    minWidth: 1024,
    minHeight: 680,
    show: false,
    backgroundColor: "#101a1e",
    title: "Empire: Rise",
    autoHideMenuBar: false,
    webPreferences: {
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true,
      devTools: !app.isPackaged
    }
  });

  mainWindow.once("ready-to-show", () => mainWindow.show());
  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith("https://") || url.startsWith("http://")) shell.openExternal(url);
    return { action: "deny" };
  });
  const expectedUrl = pathToFileURL(indexPath).href;
  mainWindow.webContents.on("will-navigate", (event, url) => {
    if (url !== expectedUrl) event.preventDefault();
  });
  mainWindow.loadFile(indexPath);
  mainWindow.on("closed", () => { mainWindow = null; });
}

app.whenReady().then(() => {
  createMenu();
  createWindow();
  app.on("activate", () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on("window-all-closed", () => {
  if (process.platform !== "darwin") app.quit();
});
