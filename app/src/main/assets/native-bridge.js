(function () {
  const firstLaunchKey = 'all_media_first_launch_done_v1';
  const historyKey = 'all_media_download_history_v1';
  const queueKey = 'all_media_download_queue_v1';
  const path = window.location.pathname;
  const isHome = path.endsWith('/home/BlackHoleHome.html');
  const isDownloads = path.endsWith('/downloads/Downloads.html');
  const isQueue = path.endsWith('/queue/DownloadQueue.html');
  const isWelcome = path.endsWith('/welcome/Welcome.html');
  const isMore = path.endsWith('/more/SecondaryViews.html');

  document.querySelectorAll('img[src^="https://lh3.googleusercontent.com/"]').forEach((image) => {
    image.src = '../../uploads/img_20261105_170615-045c01.png';
  });

  function show(id, visible) {
    document.getElementById(id)?.classList.toggle('hidden', !visible);
  }

  function formatSize(bytes) {
    if (!bytes || bytes <= 0) return 'Size unavailable';
    const units = ['B', 'KB', 'MB', 'GB'];
    let value = bytes;
    let unit = 0;
    while (value >= 1024 && unit < units.length - 1) {
      value /= 1024;
      unit += 1;
    }
    return `${value.toFixed(1)} ${units[unit]}`;
  }

  function formatDuration(seconds) {
    const value = Math.max(0, Number(seconds) || 0);
    const minutes = Math.floor(value / 60);
    const remainder = Math.floor(value % 60);
    return `${minutes}:${String(remainder).padStart(2, '0')}`;
  }

  function historyForUi(items) {
    return items.map((item, index) => {
      const ext = (item.name.split('.').pop() || '').toUpperCase();
      const quality = ext === 'MP3' || ext === 'M4A' ? 'Audio' : 'Video';
      return {
        id: index + 1,
        uri: item.uri,
        fileName: item.name,
        ext,
        qualityLabel: quality,
        sizeLabel: formatSize(item.size),
        location: 'Downloads/VideoSaver',
        status: 'Completed',
        unavailable: false,
        timestamp: item.time,
      };
    });
  }

  function syncHistory(items) {
    window.__nativeHistory = items || [];
    const mapped = historyForUi(items || []);
    try {
      localStorage.setItem(historyKey, JSON.stringify(mapped));
    } catch (error) {
      console.warn('Could not sync download history', error);
    }
    if (isHome && typeof window.loadHistory === 'function') window.loadHistory();
    if (isDownloads && typeof window.loadDownloads === 'function') window.loadDownloads();
  }

  function syncQueue(items) {
    const idMap = {};
    const mapped = (items || []).map((item, index) => {
      const numericId = index + 1;
      idMap[numericId] = item.id;
      return {
        id: numericId,
        nativeId: item.id,
        fileName: item.url,
        url: item.url,
        ext: 'MP4',
        quality: 'Selected',
        totalMb: 0,
        progress: item.progress || 0,
        speed: 0,
        status: item.status,
        errorMsg: item.error || '',
      };
    });
    window.__nativeQueueIds = idMap;
    try {
      localStorage.setItem(queueKey, JSON.stringify(mapped));
    } catch (error) {
      console.warn('Could not sync download queue', error);
    }
    if (isQueue && typeof window.loadQueue === 'function') window.loadQueue();
  }

  function setHomeError(message) {
    const title = document.getElementById('url-error-title');
    const description = document.getElementById('url-error-desc');
    if (title) title.textContent = 'Could not continue';
    if (description) description.textContent = message;
    show('analyzing-card', false);
    show('caught-card', false);
    show('url-error-card', true);
  }

  function updateHome(state) {
    if (state.link && !window.__allMediaCurrentUrl) {
      window.__allMediaCurrentUrl = state.link;
      const input = document.getElementById('paste-input');
      if (input) input.value = state.link;
    }

    show('analyzing-card', !!state.analyzing);
    if (state.error) setHomeError(state.error);
    else show('url-error-card', false);

    if (state.info) {
      const info = state.info;
      window.__allMediaCurrentUrl = info.url;
      show('caught-card', true);
      show('analyzing-card', false);
      const text = document.getElementById('caught-text');
      const title = document.getElementById('media-title');
      const uploader = document.getElementById('media-uploader');
      const duration = document.getElementById('media-duration');
      if (text) text.textContent = info.url;
      if (title) title.textContent = info.title;
      if (uploader) uploader.textContent = [info.uploader, info.site].filter(Boolean).join(' • ');
      if (duration) duration.textContent = formatDuration(info.duration);
      const thumbnail = document.querySelector('#caught-card .relative.w-20');
      if (thumbnail && info.thumbnail) {
        let image = thumbnail.querySelector('img');
        if (!image) {
          image = document.createElement('img');
          image.alt = '';
          image.className = 'absolute inset-0 w-full h-full object-cover';
          thumbnail.prepend(image);
        }
        if (image.src !== info.thumbnail) image.src = info.thumbnail;
      }

      const qualities = info.qualities || [];
      const available = new Set(qualities.map((quality) => String(quality.height)));
      const bestQuality = qualities.reduce(
        (best, quality) => (quality.height > (best?.height || 0) ? quality : best),
        null
      );
      document.querySelectorAll('.quality-btn').forEach((button) => {
        const height = String(button.dataset.quality || '').replace(/\D/g, '');
        if (height) button.classList.toggle('hidden', !available.has(height));
        const quality = height
          ? qualities.find((item) => String(item.height) === height)
          : bestQuality;
        const size = Number(quality?.size) || 0;
        const sizeLabel = size > 0 ? `~${formatSize(size)}` : 'Size unavailable';
        button.dataset.size = sizeLabel;
        button.dataset.mb = size > 0 ? String(size / (1024 * 1024)) : '';
        const sizeText = button.querySelector(':scope > span:last-child');
        if (sizeText) sizeText.textContent = `MP4 • ${sizeLabel}`;
      });
      const selectedQuality = document.querySelector('.quality-btn[aria-pressed="true"]');
      if (selectedQuality && typeof window.selectQuality === 'function') {
        window.selectQuality(selectedQuality);
      }
    } else if (!state.analyzing && !state.downloading && !state.link) {
      show('caught-card', false);
    }

    const downloadButton = document.getElementById('download-btn');
    if (downloadButton) {
      downloadButton.disabled = !state.ready || state.downloading || !state.info;
      downloadButton.classList.toggle('opacity-50', downloadButton.disabled);
    }
    const manager = document.getElementById('download-manager');
    const activeList = document.getElementById('active-downloads-list');
    if (manager) manager.classList.toggle('hidden', !state.downloading);
    if (activeList && state.downloading) {
      activeList.replaceChildren();
      const label = document.createElement('p');
      label.className = 'font-body text-body-md text-on-canvas';
      label.textContent = state.statusLine || 'Preparing download…';
      const progress = document.createElement('progress');
      progress.max = 100;
      progress.value = state.progress || 0;
      progress.className = 'w-full accent-accent';
      const cancel = document.createElement('button');
      cancel.type = 'button';
      cancel.className = 'rounded-full border border-dark-outline-variant px-gutter-sm py-gutter-xs font-body text-label-sm text-on-canvas';
      cancel.textContent = 'Cancel download';
      cancel.onclick = () => window.AndroidApp.cancelDownload();
      activeList.append(label, progress, cancel);
    }

    if (state.message && typeof window.showStatus === 'function') window.showStatus(state.message);
  }

  window.displayCaughtItem = function (text) {
    const url = String(text || '').trim();
    if (!url) {
      setHomeError('Paste a media link first.');
      return;
    }
    window.__allMediaCurrentUrl = url;
    const input = document.getElementById('paste-input');
    if (input) input.value = url;
    show('url-error-card', false);
    show('caught-card', false);
    show('analyzing-card', true);
    const audio = document.getElementById('mode-audio-btn')?.getAttribute('aria-selected') === 'true';
    window.AndroidApp.analyzeLink(url, audio);
  };

  if (isHome) {
    window.startDownload = function () {
      if (!window.__allMediaCurrentUrl) {
        setHomeError('Analyze a media link before downloading.');
        return;
      }
      const audio = document.getElementById('mode-audio-btn')?.getAttribute('aria-selected') === 'true';
      const selectedQuality = document.querySelector('.quality-btn[aria-pressed="true"]');
      const height = audio ? 0 : Number((selectedQuality?.dataset.quality || '').replace(/\D/g, '')) || 0;
      const format = document.querySelector('.audio-fmt-btn[aria-pressed="true"]')?.dataset.audioFormat || 'MP3';
      window.AndroidApp.startDownload(height, audio, format);
    };

    const oldClearCaught = window.clearCaught;
    window.clearCaught = function () {
      if (typeof oldClearCaught === 'function') oldClearCaught();
      window.__allMediaCurrentUrl = '';
      window.AndroidApp.clearLink();
    };

    window.handleOrbTap = function () {
      const text = window.AndroidApp.pasteClipboard();
      if (text) window.displayCaughtItem(text);
      else if (typeof window.showStatus === 'function') window.showStatus('Clipboard is empty');
    };

    window.openHistoryItem = (id) => window.AndroidApp.openHistory(Number(id) - 1);
    window.shareHistoryItem = (id) => window.AndroidApp.shareHistory(Number(id) - 1);
    const requestDeleteHistoryItem = window.requestDeleteHistoryItem;
    window.requestDeleteHistoryItem = (id) => {
      window.__nativeDeleteId = Number(id) - 1;
      if (typeof requestDeleteHistoryItem === 'function') requestDeleteHistoryItem(id);
    };
    window.confirmDeleteHistory = () => {
      if (Number.isInteger(window.__nativeDeleteId)) {
        window.AndroidApp.removeHistory(window.__nativeDeleteId);
      }
    };
    const requestRenameHistoryItem = window.requestRenameHistoryItem;
    window.requestRenameHistoryItem = (id) => {
      window.__nativeRenameId = Number(id) - 1;
      if (typeof requestRenameHistoryItem === 'function') requestRenameHistoryItem(id);
    };
    window.confirmRename = () => {
      const input = document.getElementById('rename-input');
      if (Number.isInteger(window.__nativeRenameId) && input?.value.trim()) {
        window.AndroidApp.renameHistory(window.__nativeRenameId, input.value.trim());
      }
      document.getElementById('rename-box')?.classList.add('hidden');
    };
  }

  if (isDownloads) {
    window.openItem = (id) => window.AndroidApp.openHistory(Number(id) - 1);
    window.shareItem = (id) => window.AndroidApp.shareHistory(Number(id) - 1);
    window.startDelete = (id) => {
      window.__nativeDeleteId = Number(id) - 1;
      const message = document.getElementById('dl-delete-text');
      const item = (window.__nativeHistory || [])[window.__nativeDeleteId];
      if (message) message.textContent = item ? `Delete ${item.name}?` : 'Delete this file?';
      document.getElementById('dl-delete-box')?.classList.remove('hidden');
    };
    window.confirmDelete = () => {
      if (Number.isInteger(window.__nativeDeleteId)) {
        window.AndroidApp.removeHistory(window.__nativeDeleteId);
        document.getElementById('dl-delete-box')?.classList.add('hidden');
      }
    };
    window.startRename = (id) => {
      window.__nativeRenameId = Number(id) - 1;
      const item = (window.__nativeHistory || [])[window.__nativeRenameId];
      const input = document.getElementById('dl-rename-input');
      if (input && item) input.value = item.name.replace(/\.[^.]+$/, '');
      document.getElementById('dl-rename-box')?.classList.remove('hidden');
    };
    window.confirmRename = () => {
      const name = document.getElementById('dl-rename-input')?.value || '';
      if (Number.isInteger(window.__nativeRenameId)) {
        window.AndroidApp.renameHistory(window.__nativeRenameId, name);
        document.getElementById('dl-rename-box')?.classList.add('hidden');
      }
    };
  }

  if (isQueue) {
    window.addLinksToQueue = function () {
      const input = document.getElementById('queue-urls-input');
      const urls = (input?.value || '').split(/\r?\n/).map((url) => url.trim()).filter(Boolean);
      const preset = document.getElementById('queue-preset')?.value || 'MP4|Best|0';
      const [format, quality] = preset.split('|');
      const audio = /^(MP3|M4A)$/i.test(format);
      const height = Number((quality || '').replace(/\D/g, '')) || 0;
      if (!urls.length) {
        if (typeof window.showToast === 'function') window.showToast('Enter at least one media URL');
        return;
      }
      window.AndroidApp.enqueueLinks(JSON.stringify(urls), height, audio, format || 'MP3');
      if (input) input.value = '';
    };
    window.removeQueueItem = (id) => {
      const nativeId = window.__nativeQueueIds?.[Number(id)];
      if (nativeId) window.AndroidApp.removeQueuedDownload(nativeId);
    };
    window.retryQueueItem = (id) => {
      const nativeId = window.__nativeQueueIds?.[Number(id)];
      if (nativeId) window.AndroidApp.retryQueuedDownload(nativeId);
    };
    window.clearCompleted = () => window.AndroidApp.clearCompletedQueue();
  }

  if (isMore) {
    window.checkEngineUpdates = () => window.AndroidApp.updateEngine();
  }

  window.allMediaNativeStateUpdated = function (state) {
    if (isWelcome) {
      if (window.AndroidApp.isFirstLaunchDone()) {
        window.location.replace('../home/BlackHoleHome.html');
      } else {
        window.completeFirstLaunch = function () {
          try {
            localStorage.setItem(firstLaunchKey, 'true');
          } catch (error) {
            console.warn('Could not persist welcome state in local storage', error);
          }
          window.AndroidApp.completeFirstLaunch();
        };
      }
      return;
    }

    syncHistory(state.history || []);
    syncQueue(state.queue || []);
    if (isMore && typeof window.updateStorageManager === 'function') {
      window.updateStorageManager(state);
    }
    if (isHome) {
      if (state.link && !window.__allMediaCurrentUrl) {
        window.__allMediaCurrentUrl = state.link;
        const input = document.getElementById('paste-input');
        if (input) input.value = state.link;
      }
      updateHome(state);
    }
    if (state.engineStatus && isHome && typeof window.showStatus === 'function') {
      window.showStatus(state.engineStatus);
    }
    if (state.message && isMore && typeof window.showToast === 'function') {
      window.showToast(state.message);
    }
  };

  if (isWelcome && window.AndroidApp.isFirstLaunchDone()) {
    window.location.replace('../home/BlackHoleHome.html');
  }
})();
