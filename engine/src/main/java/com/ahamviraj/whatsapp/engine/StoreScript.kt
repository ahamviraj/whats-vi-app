package com.ahamviraj.whatsapp.engine

/**
 * JavaScript injected into WhatsApp Web to read its internal Store.
 *
 * WhatsApp Web is a webpack bundle; `window.require('WAWebCollections')` exposes the
 * live chat/message collections. The script posts compact JSON snapshots through the
 * `WaviBridge` web-message channel. It is idempotent and re-injected after navigations.
 */
internal object StoreScript {

    const val CHECK_JS = "(function(){return !!window.__WAVI_STORE__;})()"

    val INJECT_JS = """
        (function () {
          if (window.__WAVI_STORE__) { return; }
          window.__WAVI_STORE__ = true;

          function post(payload) {
            try {
              if (window.WaviBridge && window.WaviBridge.postMessage) {
                window.WaviBridge.postMessage(JSON.stringify(payload));
              }
            } catch (e) {}
          }

          function str(value) {
            if (value === null || value === undefined) { return ''; }
            if (typeof value === 'string') { return value; }
            if (value._serialized) { return value._serialized; }
            return String(value);
          }

          function isMediaType(type) {
            return type === 'image' || type === 'video' || type === 'ptt' ||
              type === 'audio' || type === 'document' || type === 'sticker' ||
              type === 'gif' || type === 'ptv' || type === 'album';
          }

          function mediaContentInfo(msg) {
            try {
              return (msg.mediaObject && msg.mediaObject.contentInfo) ||
                msg.mediaData || msg.__x_mediaData || {};
            } catch (e) { return {}; }
          }

          function mediaPreview(msg, type) {
            try {
              var ci = mediaContentInfo(msg);
              if (type === 'image') {
                var body = str(msg.body);
                if (body && body.charAt(0) === '/') { return body; }
              }
              if (typeof ci._preview === 'string' && ci._preview) { return ci._preview; }
              if (typeof ci.preview === 'string' && ci.preview) { return ci.preview; }
              var md = msg.mediaData || msg.__x_mediaData || {};
              if (typeof md.preview === 'string' && md.preview) { return md.preview; }
              if (typeof md._preview === 'string' && md._preview) { return md._preview; }
            } catch (e) {}
            return '';
          }

          function mediaCaption(msg, type) {
            var caption = str(msg.caption);
            if (caption) { return caption; }
            if (type === 'document') {
              var md = msg.mediaData || msg.__x_mediaData || {};
              return str(msg.filename) || str(md.filename);
            }
            return '';
          }

          function lastMessageOf(chat) {
            try {
              if (chat.lastMessage) { return chat.lastMessage; }
              var msgs = chat.msgs;
              if (!msgs) { return null; }
              if (msgs.getModelsArray) {
                var arr = msgs.getModelsArray();
                return arr.length ? arr[arr.length - 1] : null;
              }
              if (msgs.length) { return msgs.at(msgs.length - 1); }
            } catch (e) {}
            return null;
          }

          function serializeChat(chat) {
            try {
              var last = lastMessageOf(chat);
              var lastType = last ? (str(last.type) || 'message') : '';
              var lastBody = last
                ? (isMediaType(lastType) ? mediaCaption(last, lastType) : str(last.body))
                : '';
              return {
                id: str(chat.id),
                name: str(chat.name) || str(chat.formattedTitle) ||
                      str(chat.contact && chat.contact.name) ||
                      str(chat.id && chat.id.user),
                isGroup: !!chat.isGroup,
                unreadCount: chat.unreadCount || 0,
                timestamp: chat.t || 0,
                archived: !!chat.archive,
                pinned: !!chat.pin,
                lastMessageText: last ? (lastBody || ('[' + lastType + ']')) : '',
                lastMessageTimestamp: last ? (last.t || 0) : 0,
                lastMessageFromMe: last ? !!(last.id && last.id.fromMe) : false
              };
            } catch (e) { return null; }
          }

          function serializeMessage(msg, fallbackChatId) {
            try {
              var id = msg.id || {};
              var type = str(msg.type) || 'unknown';
              var md = msg.mediaData || msg.__x_mediaData || {};
              var ci = mediaContentInfo(msg);
              var caption = mediaCaption(msg, type);
              return {
                id: str(id),
                chatId: str(id.remote) || fallbackChatId || '',
                fromMe: !!id.fromMe,
                timestamp: msg.t || 0,
                type: type,
                body: isMediaType(type) ? caption : str(msg.body),
                senderId: str(msg.author) || str(msg.from),
                isForwarded: !!msg.isForwarded,
                ack: msg.ack || 0,
                caption: caption,
                thumbnail: mediaPreview(msg, type),
                mimeType: str(msg.mimetype) || str(md.mimetype) || str(ci.mimetype),
                mediaWidth: Number(msg.width || md.width || ci.width || 0),
                mediaHeight: Number(msg.height || md.height || ci.height || 0),
                mediaDuration: Number(msg.duration || md.duration || ci.duration || 0),
                fileName: str(msg.filename) || str(md.filename) || str(ci.filename),
                mediaSize: Number(msg.size || md.size || ci.size || 0)
              };
            } catch (e) { return null; }
          }

          function postMessage(msg, event) {
            var chatId = str(msg && msg.id && msg.id.remote);
            var m = serializeMessage(msg, chatId);
            if (m && m.id && m.chatId) {
              post({ type: 'message', event: event || 'add', data: m });
              return true;
            }
            return false;
          }

          function chatsSnapshot(cols) {
            try {
              var arr = cols.Chat.getModelsArray() || [];
              var out = [];
              for (var i = 0; i < arr.length; i++) {
                var c = serializeChat(arr[i]);
                if (c && c.id) { out.push(c); }
              }
              var json = JSON.stringify(out);
              if (json === lastChatsJson) { return; }
              lastChatsJson = json;
              post({ type: 'chats', data: out });
            } catch (e) {
              post({ type: 'error', error: 'chats: ' + (e && e.message ? e.message : e) });
            }
          }

          function messagesSnapshot(cols, chatId, limit) {
            try {
              var arr = cols.Chat.getModelsArray() || [];
              var chat = null;
              for (var i = 0; i < arr.length; i++) {
                if (str(arr[i].id) === chatId) { chat = arr[i]; break; }
              }
              if (!chat) { return; }
              var msgs = chat.msgs;
              var list = msgs && msgs.getModelsArray ? msgs.getModelsArray() : [];
              var start = Math.max(0, list.length - (limit || 50));
              var out = [];
              for (var j = start; j < list.length; j++) {
                var m = serializeMessage(list[j], chatId);
                if (m && m.id) { out.push(m); }
              }
              post({ type: 'messages', chatId: chatId, data: out });
            } catch (e) {}
          }

          function findChat(cols, chatId) {
            try {
              var arr = cols.Chat.getModelsArray() || [];
              for (var i = 0; i < arr.length; i++) {
                if (str(arr[i].id) === chatId) { return arr[i]; }
              }
            } catch (e) {}
            return null;
          }

          function findMessage(cols, chatId, messageId) {
            var chat = findChat(cols, chatId);
            if (!chat) { return null; }
            try {
              var msgs = chat.msgs;
              var list = msgs && msgs.getModelsArray ? msgs.getModelsArray() : [];
              for (var i = 0; i < list.length; i++) {
                if (str(list[i].id) === messageId) { return list[i]; }
              }
            } catch (e) {}
            return null;
          }

          function sendErrorText(e) {
            if (!e) { return 'unknown error'; }
            if (e.message) { return String(e.message); }
            return String(e);
          }

          function mediaError(chatId, messageId, error) {
            post({
              type: 'media-error',
              chatId: chatId,
              messageId: messageId,
              error: error || 'download failed'
            });
          }

          function downloadMedia(chatId, messageId) {
            var cols = window.__WAVI_COLS__;
            if (!cols) {
              mediaError(chatId, messageId, 'store not ready');
              return;
            }
            var msg = findMessage(cols, chatId, messageId);
            if (!msg) {
              mediaError(chatId, messageId, 'message not found');
              return;
            }
            var type = str(msg.type);
            var mediaType = {
              image: 'image',
              video: 'video',
              ptt: 'ptt',
              audio: 'audio',
              document: 'document',
              sticker: 'sticker',
              gif: 'gif',
              ptv: 'ptv'
            }[type];
            if (!mediaType) {
              mediaError(chatId, messageId, 'unsupported media');
              return;
            }
            var ci = mediaContentInfo(msg);
            var mime = str(msg.mimetype) || str(ci.mimetype);
            if (!mime && type === 'image') { mime = 'image/jpeg'; }
            mime = mime || 'application/octet-stream';
            var qpl = null;
            try {
              qpl = window.require('WAWebStartMediaDownloadQpl')
                .startMediaDownloadQpl({ entryPoint: 'WaviMedia' });
            } catch (e) {
              qpl = {
                addAnnotations: function () {},
                addPoint: function () {},
                endSuccess: function () {},
                endFailWithError: function () {}
              };
            }
            var dm = null;
            try {
              dm = window.require('WAWebDownloadManager').downloadManager;
            } catch (e) {}
            if (!dm || typeof dm.downloadAndMaybeDecrypt !== 'function') {
              mediaError(chatId, messageId, 'download API unavailable');
              return;
            }
            post({
              type: 'media-start',
              chatId: chatId,
              messageId: messageId,
              mimeType: mime,
              size: Number(msg.size || ci.size || 0)
            });
            try {
              dm.downloadAndMaybeDecrypt({
                directPath: str(msg.directPath) || str(ci.directPath),
                encFilehash: str(msg.encFilehash) || str(ci.encFilehash),
                filehash: str(msg.filehash) || str(ci.filehash),
                mediaKey: str(msg.mediaKey) || str(ci.mediaKey),
                mimetype: mime,
                type: mediaType,
                signal: new AbortController().signal,
                userDownloadAttemptCount: 0,
                downloadQpl: qpl
              }).then(function (buffer) {
                var size = buffer && (buffer.byteLength || buffer.size || 0);
                if (!size) {
                  mediaError(chatId, messageId, 'empty media');
                  return;
                }
                var reader = new FileReader();
                reader.onload = function () {
                  var data = String(reader.result || '');
                  var comma = data.indexOf(',');
                  var base64 = comma >= 0 ? data.slice(comma + 1) : data;
                  if (!base64) {
                    mediaError(chatId, messageId, 'empty media');
                    return;
                  }
                  var offset = 0;
                  function next() {
                    if (offset >= base64.length) {
                      post({
                        type: 'media-end',
                        chatId: chatId,
                        messageId: messageId
                      });
                      return;
                    }
                    var part = base64.slice(offset, offset + 65536);
                    offset += part.length;
                    post({
                      type: 'media-chunk',
                      chatId: chatId,
                      messageId: messageId,
                      data: part
                    });
                    setTimeout(next, 0);
                  }
                  next();
                };
                reader.onerror = function () {
                  mediaError(chatId, messageId, 'encode failed');
                };
                reader.readAsDataURL(new Blob([buffer]));
              }, function (e) {
                mediaError(chatId, messageId, sendErrorText(e));
              });
            } catch (e) {
              mediaError(chatId, messageId, sendErrorText(e));
            }
          }

          function sendText(chatId, text) {
            var value = String(text == null ? '' : text);
            if (!value.trim()) {
              post({ type: 'send-result', chatId: chatId, ok: false, error: 'empty message' });
              return;
            }
            var cols = window.__WAVI_COLS__;
            if (!cols) {
              post({ type: 'send-result', chatId: chatId, ok: false, error: 'store not ready' });
              return;
            }
            var chat = findChat(cols, chatId);
            if (!chat) {
              post({ type: 'send-result', chatId: chatId, ok: false, error: 'chat not found' });
              return;
            }
            var done = false;
            function finish(ok, error, model) {
              if (done) { return; }
              done = true;
              var messageId = '';
              try { messageId = model ? str(model.id) : ''; } catch (e) {}
              post({
                type: 'send-result',
                chatId: chatId,
                ok: !!ok,
                error: error || '',
                messageId: messageId
              });
            }
            function handle(result) {
              if (result && typeof result.then === 'function') {
                result.then(function (model) { finish(true, '', model); },
                  function (e) { finish(false, sendErrorText(e)); });
              } else {
                finish(true, '', result);
              }
            }
            try {
              var mod = window.require('WAWebSendTextMsgChatAction');
              if (mod && typeof mod.sendTextMsgToChat === 'function') {
                handle(mod.sendTextMsgToChat(chat, value));
                return;
              }
            } catch (e) {}
            try {
              if (typeof chat.sendMessage === 'function') {
                handle(chat.sendMessage(value));
                return;
              }
            } catch (e) {}
            finish(false, 'send API unavailable');
          }

          var attempts = 0;
          var lastChatsJson = null;
          function init() {
            attempts++;
            var cols = null;
            try {
              cols = window.require ? window.require('WAWebCollections') : null;
            } catch (e) {
              cols = null;
            }
            if (!cols || !cols.Chat) {
              if (attempts < 240) {
                setTimeout(init, 1000);
              } else {
                post({ type: 'error', error: 'WAWebCollections unavailable' });
              }
              return;
            }

            window.__WAVI_COLS__ = cols;
            post({ type: 'store-ready' });
            chatsSnapshot(cols);

            var pending = null;
            function scheduleChats() {
              if (pending) { return; }
              pending = setTimeout(function () {
                pending = null;
                chatsSnapshot(cols);
              }, 5000);
            }

            try { cols.Chat.on('change', scheduleChats); } catch (e) {}
            try { cols.Chat.on('add', scheduleChats); } catch (e) {}
            try { cols.Chat.on('remove', scheduleChats); } catch (e) {}

            try {
              if (cols.Msg && cols.Msg.on) {
                cols.Msg.on('add', function (msg) {
                  if (postMessage(msg, 'add')) { scheduleChats(); }
                });
                cols.Msg.on('change', function (msg) {
                  postMessage(msg, 'change');
                });
              }
            } catch (e) {}

            setInterval(function () { chatsSnapshot(cols); }, 60000);
          }

          window.__WAVI_SNAPSHOT__ = function (chatId, limit) {
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { return; }
              if (chatId) {
                messagesSnapshot(cols, chatId, limit);
              } else {
                chatsSnapshot(cols);
              }
            } catch (e) {}
          };

          window.__WAVI_SEND_TEXT__ = function (chatId, text) {
            try {
              sendText(chatId, text);
            } catch (e) {
              post({
                type: 'send-result',
                chatId: chatId,
                ok: false,
                error: sendErrorText(e)
              });
            }
          };

          window.__WAVI_DOWNLOAD_MEDIA__ = function (chatId, messageId) {
            try {
              downloadMedia(chatId, messageId);
            } catch (e) {
              mediaError(chatId, messageId, sendErrorText(e));
            }
          };

          init();
        })();
    """.trimIndent()
}
