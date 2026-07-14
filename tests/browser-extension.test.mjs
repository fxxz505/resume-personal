import assert from 'node:assert/strict'
import { access, readFile } from 'node:fs/promises'

const extensionRoot = new URL('../extension/', import.meta.url)
const [manifest, popup, capture, bridge, pageListener, dataPage, api, integration, favoritesPage, trackingPage] = await Promise.all([
  readFile(new URL('manifest.json', extensionRoot), 'utf8'),
  readFile(new URL('popup/popup.js', extensionRoot), 'utf8'),
  readFile(new URL('content/job-reader.js', extensionRoot), 'utf8'),
  readFile(new URL('content/workbench-bridge.js', extensionRoot), 'utf8'),
  readFile(new URL('../src/composables/useExtensionIntegration.ts', import.meta.url), 'utf8'),
  readFile(new URL('../src/views/personal/DataPage.vue', import.meta.url), 'utf8'),
  readFile(new URL('../src/api/index.ts', import.meta.url), 'utf8'),
  readFile(new URL('../src/utils/extensionIntegration.ts', import.meta.url), 'utf8'),
  readFile(new URL('../src/views/personal/FavoritesPage.vue', import.meta.url), 'utf8'),
  readFile(new URL('../src/views/personal/TrackingPage.vue', import.meta.url), 'utf8'),
])

assert.match(manifest, /"manifest_version"\s*:\s*3/, 'extension must use Manifest V3')
assert.match(manifest, /"activeTab"/, 'extension may access only the active user-selected tab')
assert.match(manifest, /"scripting"/, 'extension needs temporary user-triggered script injection')
assert.doesNotMatch(manifest, /"cookies"|"webRequest"|"downloads"|"notifications"/, 'extension must not request invasive permissions')
assert.match(popup, /userConfirmedAt/, 'popup must include an explicit confirmation timestamp before saving')
assert.match(popup, /chrome\.storage\.local/, 'popup must persist pairing and offline queue locally')
assert.match(popup, /DRAFT_KEY/, 'popup must define a dedicated local draft key')
assert.match(popup, /saveDraft\(/, 'captured and edited fields must be saved locally')
assert.match(popup, /restoreDraft\(/, 'the current page draft must be restored when the popup reopens')
assert.match(popup, /clearDraft\(/, 'a successful save must clear the local draft')
assert.match(popup, /jobForm\.addEventListener\('input'/, 'typing into any job form field must update the draft')
assert.match(popup, /verifyWorkspace\(/, 'popup must verify a ResumePro page before sending a favorite')
assert.match(popup, /RESUMEPRO_EXTENSION_PING/, 'popup must use an explicit workspace handshake')
assert.match(popup, /sender\?\.tab\?\.id/, 'popup must only accept a response from the target workspace tab')
assert.match(popup, /action: 'save_favorite'/, 'plugin saves must target the favorites list by default')
assert.doesNotMatch(popup, /record_manual_application|manual-apply/, 'plugin must not offer saving an application record')
assert.match(capture, /innerText/, 'capture must read visible page text only')
assert.doesNotMatch(capture, /cookie|localStorage|sessionStorage|fetch\(/i, 'capture must not read browser storage, cookies, or site APIs')
assert.match(capture, /LOCATION_SELECTORS/, 'capture must prefer page location elements before text fallback')
assert.match(capture, /DESCRIPTION_SELECTORS/, 'capture must prefer visible job-description elements before text fallback')
assert.match(capture, /MAX_DESCRIPTION_LENGTH/, 'captured visible descriptions must be size-limited')
assert.doesNotMatch(manifest, /bytedance:\/\/dispatch_message/, 'extension CSP must not include invalid browser-private schemes')
assert.match(pageListener, /RESUMEPRO_EXTENSION_SAVE/, 'workbench must process the confirmed extension save message')
assert.match(pageListener, /RESUMEPRO_EXTENSION_PING/, 'workbench must acknowledge the extension handshake')
assert.match(bridge, /RESUMEPRO_EXTENSION_PING/, 'bridge must ask the page application to confirm it is ready')
assert.match(bridge, /RESUMEPRO_EXTENSION_PONG/, 'bridge must wait for the page application handshake response')
assert.match(bridge, /return true/, 'bridge must keep the extension response channel open while the page confirms readiness')
assert.match(bridge, /window\.postMessage\(\{ type: 'RESUMEPRO_EXTENSION_PING' \}/, 'bridge must not report a workspace as ready before the Vue application responds')
assert.match(pageListener, /validateExtensionPairingCode/, 'workbench must reject unpaired extension messages')
assert.match(dataPage, /generateExtensionPairingCode/, 'data page must let the user create a pairing code')
assert.match(api, /saveConfirmedExtensionJob/, 'local API must deduplicate confirmed extension saves')
assert.match(api, /saveConfirmedExtensionFavorite/, 'local API must persist confirmed extension jobs as favorites')
assert.match(capture, /sourceUrl: location\.href/, 'extension must capture the full current recruiting-page URL')
assert.match(popup, /sourceUrl: draft\.sourceUrl/, 'popup must retain the original URL while using a separate normalized key')
assert.match(integration, /jobUrl: request\.draft\.sourceUrl\.trim\(\)/, 'saved favorites must preserve the complete original recruiting-page URL')
assert.match(integration, /salaryText: request\.draft\.salaryText/, 'plugin salary text must be retained for website lists and later application tracking')
assert.match(integration, /platform: request\.draft\.sourcePlatform/, 'plugin source platform must be retained as the website source field')
assert.match(favoritesPage, /displaySalary\(job\)/, 'favorite list must display the plugin salary text before numeric fallback')
assert.match(favoritesPage, /displayPlatform\(job\.platform\)/, 'favorite list must render the plugin source using the shared display label')
assert.match(favoritesPage, /displayJobSource/, 'favorite list must identify captured platform domains as browser plugin entries')
assert.match(favoritesPage, /selectedFavorite/, 'clicking a favorite must select it for detail display')
assert.match(favoritesPage, /openFavoriteDetail/, 'favorite cards must open a detail dialog')
assert.match(favoritesPage, /role="dialog"/, 'favorite detail must be rendered as an accessible dialog')
assert.match(favoritesPage, /selectedFavorite\.jobDescription/, 'favorite detail must show the saved job description')
assert.match(favoritesPage, /selectedFavorite\.jobUrl/, 'favorite detail must expose the original recruiting-page URL')
assert.match(trackingPage, /displayApplicationSource/, 'application list must safely display plugin and website source entries')
assert.match(trackingPage, /displayJobSource/, 'application list must share the same browser plugin source label')
assert.match(trackingPage, /displayApplicationSalary/, 'application list must safely display plugin salary entries')
assert.match(trackingPage, /lg:grid-cols-12/, 'desktop application rows must use fixed grid columns so long plugin text cannot collapse the main information column')
assert.match(trackingPage, /lg:col-span-6/, 'desktop application rows must reserve a stable main-information column')
assert.match(trackingPage, /lg:col-span-5/, 'desktop application rows must reserve a separate metrics column')
assert.match(trackingPage, /role="dialog"/, 'clicking an application card must open an accessible detail dialog')
assert.match(trackingPage, /selectedApp\.jobDescription/, 'the detail dialog must show the saved job description')
assert.match(trackingPage, /selectedApp\.jobUrl/, 'the detail dialog must expose the original recruiting-page link')
assert.match(trackingPage, /detailStatusOptions/, 'the detail dialog must offer manual application status choices')
assert.match(trackingPage, /changeStatus\(selectedApp\.id, status\)/, 'selecting a status in the dialog must update the selected application')
assert.match(integration, /normalizeExtensionJobUrl\(item\.jobUrl \|\| ''\) === normalizedJobUrl/, 'URL normalization may be used only for duplicate detection')
await assert.rejects(access(new URL('../src/views/hidden/ExtensionBridge.vue', import.meta.url)), 'legacy bridge page must be removed')
