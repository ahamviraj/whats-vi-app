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
              var lastBody = last ? str(last.body) : '';
              var lastType = last ? (str(last.type) || 'message') : '';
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
              return {
                id: str(id),
                chatId: str(id.remote) || fallbackChatId || '',
                fromMe: !!id.fromMe,
                timestamp: msg.t || 0,
                type: str(msg.type) || 'unknown',
                body: str(msg.body),
                senderId: str(msg.author) || str(msg.from),
                isForwarded: !!msg.isForwarded,
                ack: msg.ack || 0
              };
            } catch (e) { return null; }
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
                  var chatId = str(msg && msg.id && msg.id.remote);
                  var m = serializeMessage(msg, chatId);
                  if (m && m.id && m.chatId) {
                    post({ type: 'message', data: m });
                    scheduleChats();
                  }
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

          init();
        })();
    """.trimIndent()
}
