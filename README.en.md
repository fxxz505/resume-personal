# ResumePro

[简体中文](README.md) · [Phone preview](docs/mobile.png)

Write a résumé, export a PDF and track applications in your browser. The interface is in Simplified Chinese. No account, backend or AI key is required for the editor.

![Desktop preview with fictional work experience](docs/workspace.png)

## Try it locally

Use Node.js 24, npm 10+ and a recent Chromium browser.

```sh
git clone https://github.com/fxxz505/resume-personal.git
cd resume-personal
npm ci
npm run dev -- --host 127.0.0.1
```

Open the [local demo](http://127.0.0.1:5174/demo) after starting the server. If Vite selects a different port, use the printed address with `/demo` appended.

1. Cycle through 12 templates with the arrow buttons. The `template` query parameter selects the layout. The demo always shows fictional content.
2. Choose **复制并编辑** to create a separate local copy. Replace all sample details, including metrics and links. Save with Ctrl+S or Cmd+S.
3. Choose **打印 / 导出 PDF** to review issues and print. Select **Save as PDF** in the browser dialog.
4. In **职位收藏**, choose **定制简历** to tailor a copy. The default local mode prioritizes existing skills and projects without sending data to a model. Review the differences and save the copy.
5. Choose **加入待投递** to track the saved version. Mark it as submitted in **投递管理** only after applying externally.

## Where your data goes

If the editor detects changes to the same résumé or draft in another tab, saving pauses. Choose **另存为副本** before closing the tab to keep your edits as a separate copy, even if the original was deleted. Choose **载入最新内容** to discard your edits and load the latest version and draft.

The personal edition stores records in your browser. A different host, port or browser profile has separate storage. Export a backup from **数据管理** before clearing site data or switching devices. Backups contain personal information; model keys are excluded by default.

Optional AI actions send relevant text to the model provider you configure. See the [model setup guide](docs/ai-model-setup.md) (Chinese).

## Verify changes

```sh
npm run verify
npx playwright install chromium --only-shell
npm run test:browser
```

The browser suite starts a local preview of the production build. It exercises draft recovery, PDF content and links, mobile layouts and offline editing. Use fictional data in screenshots and bug reports.
