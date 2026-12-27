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

          function parseJsonValue(value) {
            if (value === null || value === undefined) { return null; }
            if (typeof value === 'string') {
              try { return JSON.parse(value); } catch (e) { return null; }
            }
            return value;
          }

          function parseArray(value) {
            var parsed = parseJsonValue(value);
            if (!parsed) { return []; }
            if (Object.prototype.toString.call(parsed) === '[object Array]') {
              return parsed;
            }
            if (typeof parsed.length === 'number') {
              var out = [];
              for (var i = 0; i < parsed.length; i++) { out.push(parsed[i]); }
              return out;
            }
            return [];
          }

          function humanizeToken(value) {
            var text = str(value).replace(/[_-]+/g, ' ').replace(/\s+/g, ' ').trim();
            if (!text) { return ''; }
            return text.charAt(0).toUpperCase() + text.slice(1);
          }

          function formatDurationWords(seconds) {
            var total = Math.max(0, Math.round(Number(seconds) || 0));
            if (total <= 0) { return ''; }
            if (total < 60) {
              return total + (total === 1 ? ' second' : ' seconds');
            }
            var minutes = Math.floor(total / 60);
            if (minutes < 60) {
              var rem = total % 60;
              return minutes + ' min' + (rem ? ' ' + rem + ' sec' : '');
            }
            var hours = Math.floor(minutes / 60);
            var mins = minutes % 60;
            if (hours === 24 && mins === 0) { return '24 hours'; }
            if (hours % 24 === 0 && mins === 0) {
              var days = hours / 24;
              return days + (days === 1 ? ' day' : ' days');
            }
            return hours + ' hour' + (hours === 1 ? '' : 's') +
              (mins ? ' ' + mins + ' min' : '');
          }

          function formatCallDuration(seconds) {
            var safe = Math.max(0, Math.round(Number(seconds) || 0));
            var hours = Math.floor(safe / 3600);
            var mins = Math.floor((safe % 3600) / 60);
            var secs = safe % 60;
            function pad(v) { return v < 10 ? '0' + v : String(v); }
            if (hours > 0) {
              return hours + ':' + pad(mins) + ':' + pad(secs);
            }
            return mins + ':' + pad(secs);
          }

          function phoneFromJid(jid) {
            var user = str(jid).split('@')[0].split(':')[0];
            var digits = user.replace(/\D/g, '');
            return digits ? ('+' + digits) : '';
          }

          function contactNameFromJid(cols, jid) {
            var value = str(jid);
            if (!value) { return ''; }
            try {
              if (cols && cols.Contact && typeof cols.Contact.get === 'function') {
                var contact = cols.Contact.get(value);
                var name = contactNameOf(contact);
                if (name) { return name; }
              }
            } catch (e) {}
            return phoneFromJid(value);
          }

          function senderNameOf(msg, cols) {
            try {
              if (msg && msg.id && msg.id.fromMe) { return 'You'; }
              var sender = parseJsonValue(msg && (msg.senderObj || msg.__x_senderObj));
              if (sender) {
                var direct = str(sender.name) || str(sender.shortName) ||
                  str(sender.pushname) || str(sender.verifiedName);
                if (direct) { return direct; }
              }
              var jid = str(msg && (msg.author || msg.from));
              var resolved = contactNameFromJid(cols, jid);
              if (resolved) { return resolved; }
            } catch (e) {}
            return '';
          }

          function callLogText(msg) {
            var fromMe = !!(msg && msg.id && msg.id.fromMe);
            var video = !!(msg && (msg.isVideoCall || msg.__x_isVideoCall));
            var outcome = str(msg && (msg.callOutcome || msg.__x_callOutcome));
            var duration = Number(msg && (msg.callDuration || msg.__x_callDuration)) || 0;
            var kind = video ? 'video call' : 'voice call';
            if (outcome === 'Missed') {
              return (fromMe ? 'Unanswered ' : 'Missed ') + kind;
            }
            if (outcome === 'Rejected' || outcome === 'Declined') {
              return 'Declined ' + kind;
            }
            if (outcome === 'AcceptedElsewhere') {
              return 'Answered on another device';
            }
            var text = (fromMe ? 'Outgoing ' : 'Incoming ') + kind;
            if ((outcome === 'Completed' || duration > 0) && duration > 0) {
              text += ' \u00b7 ' + formatCallDuration(duration);
            }
            return text;
          }

          function groupUpdateText(msg, subtype, params, cols) {
            var actor = senderNameOf(msg, cols) || 'Someone';
            var first = str(params[0]);
            var second = str(params[1]);
            switch (subtype) {
              case 'add':
                return actor === 'You'
                  ? 'You added members to the group'
                  : actor + ' added members to the group';
              case 'remove':
                return actor === 'You'
                  ? 'You removed a member from the group'
                  : actor + ' removed a member from the group';
              case 'leave':
                return actor === 'You' ? 'You left the group' : actor + ' left the group';
              case 'invite':
                return actor === 'You'
                  ? 'You joined using the invite link'
                  : actor + ' joined using the invite link';
              case 'linked_group_join':
                return 'Joined the group via a community link';
              case 'community_invite_rich':
                return second ? 'Community invite: ' + second : 'Community invite';
              case 'sub_group_link':
                return second ? 'Group linked to ' + second : 'Group linked to a community';
              case 'modify':
                return actor === 'You'
                  ? 'You changed group settings'
                  : actor + ' changed group settings';
              case 'ephemeral': {
                var seconds = Number(first) || 0;
                if (seconds > 0) {
                  return actor + ' turned on disappearing messages for ' +
                    formatDurationWords(seconds);
                }
                return actor + ' turned off disappearing messages';
              }
              case 'subject':
                return first ? 'Group name changed to ' + first : 'Group name changed';
              case 'description':
              case 'desc':
                return 'Group description changed';
              case 'icon':
                return 'Group photo changed';
              case 'announce':
                return 'Only admins can send messages';
              case 'restrict':
                return 'Group settings changed';
              case 'promote':
                return 'A member was promoted to admin';
              case 'demote':
                return 'A member is no longer an admin';
              default:
                return 'Group updated' +
                  (subtype ? ': ' + humanizeToken(subtype).toLowerCase() : '');
            }
          }

          function notificationTemplateText(msg, cols) {
            var subtype = str(msg && (msg.subtype || msg.__x_subtype));
            var params = parseArray(msg && (msg.templateParams || msg.__x_templateParams));
            function p(index) { return str(params[index]); }
            switch (subtype) {
              case 'disappearing_mode': {
                var seconds = Number(p(0)) || 0;
                if (seconds > 0) {
                  return 'Disappearing messages turned on for ' + formatDurationWords(seconds);
                }
                return 'Disappearing messages turned off';
              }
              case 'change_username': {
                var username = p(1);
                var display = p(3) || p(1) || contactNameFromJid(cols, p(2));
                if (display && username && display !== username) {
                  return display + ' changed their username to ' + username;
                }
                if (username) { return 'Username changed to ' + username; }
                return 'Username changed';
              }
              case 'contact_info_card':
                return 'Contact card shared';
              case 'biz_account_type_changed_to_hosted':
                return 'This business account is now hosted by Meta';
              case 'biz_privacy_mode_to_fb': {
                var biz = p(0);
                return (biz ? biz + ' now uses' : 'This business now uses') +
                  ' privacy settings from Facebook';
              }
              case 'block_contact': {
                var blocked = p(0) !== 'false' && p(0) !== '0';
                if (msg && msg.id && msg.id.fromMe) {
                  return blocked ? 'You blocked this contact' : 'You unblocked this contact';
                }
                return blocked ? 'Contact blocked' : 'Contact unblocked';
              }
              case 'change_number': {
                var newPhone = phoneFromJid(p(1));
                return newPhone
                  ? 'Phone number changed to ' + newPhone
                  : 'Phone number changed';
              }
              default:
                return humanizeToken(subtype) || 'Chat update';
            }
          }

          function richResponseText(msg) {
            var rich = parseJsonValue(msg && (msg.richResponse || msg.__x_richResponse));
            if (rich && rich.fragments) {
              var fragments = rich.fragments;
              if (typeof fragments.length === 'number') {
                var out = '';
                for (var i = 0; i < fragments.length; i++) {
                  var frag = fragments[i];
                  if (!frag) { continue; }
                  if (typeof frag.text === 'string') { out += frag.text; }
                  else if (frag.text && typeof frag.text.text === 'string') {
                    out += frag.text.text;
                  }
                }
                if (out.trim()) { return out.trim(); }
              }
            }
            return '';
          }

          function messageDisplayBody(msg, type, cols) {
            cols = cols || window.__WAVI_COLS__;
            try {
              if (type === 'interactive') {
                var caption = str(msg && msg.caption);
                if (caption) { return caption; }
                var body = str(msg && msg.body);
                if (body && body.charAt(0) !== '/' && body.indexOf('BEGIN:') !== 0) {
                  return body;
                }
                var header = parseJsonValue(
                  msg && (msg.interactiveHeader || msg.__x_interactiveHeader)
                );
                var title = header && (str(header.title) || str(header.subtitle));
                if (title) { return title; }
                return 'Interactive message';
              }
              if (type === 'rich_response') {
                var rich = richResponseText(msg);
                if (rich) { return rich; }
                var richBody = str(msg && msg.body);
                if (richBody && richBody.charAt(0) !== '/') { return richBody; }
                return 'Message';
              }
              if (type === 'call_log') { return callLogText(msg); }
              if (type === 'gp2') {
                var gpSubtype = str(msg && (msg.subtype || msg.__x_subtype));
                var gpParams = parseArray(msg && (msg.templateParams || msg.__x_templateParams));
                return groupUpdateText(msg, gpSubtype, gpParams, cols);
              }
              if (type === 'e2e_notification') {
                return 'Messages and calls are end-to-end encrypted. Tap to learn more.';
              }
              if (type === 'notification_template') {
                return notificationTemplateText(msg, cols);
              }
              if (type === 'revoked') {
                return msg && msg.id && msg.id.fromMe
                  ? 'You deleted this message' : 'This message was deleted';
              }
              if (type === 'ciphertext') { return 'Waiting for this message...'; }
              if (type === 'biz_content_placeholder') { return 'Business message'; }
              if (type === 'unknown') {
                var unknownSubtype = str(msg && (msg.subtype || msg.__x_subtype));
                if (unknownSubtype === 'phone_only_feature') {
                  return 'Open WhatsApp on your phone to view this message';
                }
                return 'Unsupported message';
              }
              if (type === 'notification') {
                var notice = str(msg && msg.body);
                return notice || 'Notification';
              }
              if (type === 'message_history_notice') { return 'Chat history synced'; }
              if (type === 'pinned_message') { return 'Pinned a message'; }
              if (type === 'group-history') { return 'Group history'; }
              if (type === 'poll_creation') { return 'Created a poll'; }
              if (type === 'event_creation') { return 'Created an event'; }
              if (type === 'sticker-pack') { return 'Sticker pack'; }
              if (type === 'protocol') { return 'System message'; }
              if (type === 'vcard') {
                var vcard = str(msg && msg.body);
                var match = vcard.match(/FN[^:]*:([^\r\n]+)/);
                if (match && match[1]) { return 'Contact: ' + match[1].trim(); }
                return 'Contact';
              }
              if (isMediaType(type)) { return mediaCaption(msg, type); }
              return str(msg && msg.body);
            } catch (e) {}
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

          var AVATAR_STORAGE_KEY = 'wavi_avatar_cache_v1';
          var AVATAR_URL_TTL = 12 * 60 * 60 * 1000;
          var AVATAR_EMPTY_TTL = 24 * 60 * 60 * 1000;
          var avatarAttempts = {};
          try {
            var avatarRaw = window.localStorage.getItem(AVATAR_STORAGE_KEY);
            if (avatarRaw) { avatarAttempts = JSON.parse(avatarRaw) || {}; }
          } catch (e) { avatarAttempts = {}; }

          function saveAvatarAttempts() {
            try {
              window.localStorage.setItem(AVATAR_STORAGE_KEY, JSON.stringify(avatarAttempts));
            } catch (e) {}
          }

          function contactOf(cols, chat) {
            try {
              if (cols && cols.Contact && typeof cols.Contact.get === 'function') {
                var found = cols.Contact.get(str(chat.id));
                if (found) { return found; }
              }
            } catch (e) {}
            try { return chat && chat.contact ? chat.contact : null; } catch (e) {}
            return null;
          }

          function thumbUrl(thumb) {
            if (!thumb) { return ''; }
            return str(thumb.__x_previewEurl) || str(thumb.__x_eurl) ||
              str(thumb.previewEurl) || str(thumb.eurl);
          }

          function fullThumbUrl(thumb) {
            if (!thumb) { return ''; }
            return str(thumb.__x_eurl) || str(thumb.__x_previewEurl) ||
              str(thumb.eurl) || str(thumb.previewEurl);
          }

          function thumbHasUrl(thumb) {
            return !!(thumbUrl(thumb) || fullThumbUrl(thumb));
          }

          function contactNameOf(contact) {
            if (!contact) { return ''; }
            return str(contact.name) || str(contact.pushname) ||
              str(contact.shortName) || str(contact.verifiedName);
          }

          function cachedAvatarUrl(id) {
            var rec = avatarAttempts[id];
            if (!rec || !rec.url) { return ''; }
            if (Date.now() - (rec.at || 0) > AVATAR_URL_TTL) { return ''; }
            return rec.url;
          }

          function avatarAttemptFresh(id) {
            var rec = avatarAttempts[id];
            if (!rec) { return false; }
            var ttl = rec.url ? AVATAR_URL_TTL : AVATAR_EMPTY_TTL;
            return Date.now() - (rec.at || 0) < ttl;
          }

          function profilePicThumbOf(chat, contact, cols) {
            var id = str(chat && chat.id);
            try {
              var candidates = [];
              if (chat) {
                candidates.push(chat.profilePicThumb);
                candidates.push(chat.__x_profilePicThumb);
                if (chat.contact) { candidates.push(chat.contact.__x_profilePicThumb); }
                if (chat.groupMetadata) {
                  candidates.push(chat.groupMetadata.__x_profilePicThumb);
                }
              }
              if (contact) {
                candidates.push(contact.__x_profilePicThumb);
                candidates.push(contact.profilePicThumb);
              }
              for (var i = 0; i < candidates.length; i++) {
                if (candidates[i] && thumbHasUrl(candidates[i])) {
                  return candidates[i];
                }
              }
              if (cols && cols.ProfilePicThumb && typeof cols.ProfilePicThumb.get === 'function') {
                var ids = [id];
                if (contact) {
                  var contactId = str(contact.id);
                  if (contactId && contactId !== id) { ids.push(contactId); }
                  var phone = str(contact.phoneNumber);
                  if (phone && phone !== id && phone !== contactId) { ids.push(phone); }
                }
                for (var j = 0; j < ids.length; j++) {
                  var thumb = cols.ProfilePicThumb.get(ids[j]);
                  if (thumb && thumbHasUrl(thumb)) { return thumb; }
                }
              }
            } catch (e) {}
            return null;
          }

          function avatarUrlOf(chat, contact, cols) {
            var id = str(chat && chat.id);
            try {
              var url = thumbUrl(profilePicThumbOf(chat, contact, cols));
              if (url) { return url; }
            } catch (e) {}
            return cachedAvatarUrl(id);
          }

          function avatarFullUrlOf(chat, contact, cols) {
            var id = str(chat && chat.id);
            try {
              var url = fullThumbUrl(profilePicThumbOf(chat, contact, cols));
              if (url) { return url; }
            } catch (e) {}
            var rec = avatarAttempts[id];
            if (rec) {
              var full = rec.fullUrl || rec.url || '';
              if (full && Date.now() - (rec.at || 0) <= AVATAR_URL_TTL) { return full; }
            }
            return '';
          }

          function chatLabelIds(chat) {
            var out = [];
            try {
              var raw = chat && (chat.__x_labels || chat.labels || chat.labelIds);
              if (raw && typeof raw.getModelsArray === 'function') {
                raw = raw.getModelsArray() || [];
              }
              if (raw && typeof raw.length === 'number') {
                for (var i = 0; i < raw.length; i++) {
                  var item = raw[i];
                  var id = item && typeof item === 'object'
                    ? str(item.id || item.__x_id) : str(item);
                  id = id.trim();
                  if (id && out.indexOf(id) < 0) { out.push(id); }
                }
              }
            } catch (e) {}
            return out;
          }

          function favoriteChatIds(cols) {
            var set = {};
            try {
              var coll = cols && (cols.FavoriteCollection || cols.Favorites);
              var arr = coll && typeof coll.getModelsArray === 'function'
                ? (coll.getModelsArray() || []) : [];
              for (var i = 0; i < arr.length; i++) {
                var item = arr[i];
                var id = str(item && (item.id || item.chatId || item.__x_id));
                if (id) { set[id] = true; }
              }
            } catch (e) {}
            return set;
          }

          function serializeChat(chat, cols, favorites) {
            try {
              var last = lastMessageOf(chat);
              var lastType = last ? (str(last.type) || 'message') : '';
              var lastBody = last ? messageDisplayBody(last, lastType, cols) : '';
              var id = str(chat.id);
              var isChannel = id.slice(-11) === '@newsletter';
              var isCommunity = false;
              if (!isChannel) {
                try {
                  isCommunity = !!(chat.groupMetadata && chat.groupMetadata.__x_isParentGroup);
                } catch (e) {}
              }
              var meta = null;
              if (isChannel) {
                try {
                  meta = chat.__x_newsletterMetadata || chat.newsletterMetadata || null;
                } catch (e) {}
              }
              var contact = contactOf(cols, chat);
              var isGroup = !isChannel && (id.slice(-5) === '@g.us' || !!chat.groupMetadata);
              var chatName = str(chat.name) || str(chat.formattedTitle) ||
                str(chat.__x_formattedTitle);
              if (!chatName && isCommunity) {
                try { chatName = str(chat.groupMetadata.__x_subject); } catch (e) {}
              }
              if (!chatName && meta) {
                try { chatName = str(meta.__x_name) || str(meta.name); } catch (e) {}
              }
              var contactName = contactNameOf(contact);
              var name = chatName;
              if (contactName && (!name || /^[+\d\s()-]+$/.test(name))) {
                name = contactName;
              }
              if (!name) { name = contactName || str(chat.id && chat.id.user); }
              var phoneNumber = '';
              try { phoneNumber = str(contact && contact.phoneNumber); } catch (e) {}
              if (!phoneNumber && !isGroup && !isChannel && id.slice(-5) === '@c.us') {
                phoneNumber = id;
              }
              var about = '';
              if (isChannel) {
                try {
                  about = str(meta && (meta.__x_description || meta.description));
                } catch (e) {}
              } else if (isGroup) {
                try {
                  about = str(chat.groupMetadata && (
                    chat.groupMetadata.desc || chat.groupMetadata.__x_desc
                  ));
                } catch (e) {}
              } else {
                try {
                  about = str(contact && contact.textStatusString) ||
                    (contact && typeof contact.status === 'string' ? contact.status : '');
                } catch (e) {}
              }
              return {
                id: id,
                name: name,
                isGroup: isGroup,
                isChannel: isChannel,
                isCommunity: isCommunity,
                unreadCount: chat.unreadCount || 0,
                timestamp: chat.t || 0,
                archived: !!chat.archive,
                pinned: !!chat.pin,
                lastMessageText: last ? (lastBody || ('[' + lastType + ']')) : '',
                lastMessageTimestamp: last ? (last.t || 0) : 0,
                lastMessageFromMe: last ? !!(last.id && last.id.fromMe) : false,
                avatarUrl: avatarUrlOf(chat, contact, cols),
                avatarFullUrl: avatarFullUrlOf(chat, contact, cols),
                phoneNumber: phoneNumber,
                about: about,
                labels: chatLabelIds(chat),
                isFavorite: !!(chat.__x_isFavorite || chat.isFavorite ||
                  (favorites && favorites[id]))
              };
            } catch (e) { return null; }
          }

          function reactionTextOf(entry) {
            if (!entry) { return ''; }
            try {
              return str(entry.aggregateEmoji) || str(entry.emoji) ||
                str(entry.reactionText) || str(entry.text) || '';
            } catch (e) { return ''; }
          }

          function reactionSendersOf(entry) {
            var out = [];
            try {
              var senders = entry && entry.senders;
              var list = [];
              if (senders && typeof senders.getModelsArray === 'function') {
                list = senders.getModelsArray() || [];
              } else if (senders && typeof senders.length === 'number') {
                list = senders;
              }
              for (var i = 0; i < list.length; i++) {
                var s = list[i];
                var jid = str(s && (s.senderUserJid || s.sender || s.id || s.userJid));
                if (jid) { out.push(jid); }
              }
            } catch (e) {}
            return out;
          }

          function reactionEntriesOf(holder) {
            var entries = [];
            try {
              var reactions = holder && holder.reactions;
              var list = [];
              if (reactions && typeof reactions.getModelsArray === 'function') {
                list = reactions.getModelsArray() || [];
              } else if (reactions && typeof reactions.length === 'number') {
                list = reactions;
              }
              for (var i = 0; i < list.length; i++) {
                var entry = list[i];
                var emoji = reactionTextOf(entry);
                if (!emoji) { continue; }
                entries.push({ emoji: emoji, senders: reactionSendersOf(entry) });
              }
            } catch (e) {}
            return entries;
          }

          var reactionCache = {};
          var reactionPostSeq = {};
          var messageSnapshotSeq = {};

          function hasOwnProp(obj, key) {
            return Object.prototype.hasOwnProperty.call(obj, key);
          }

          function reactionsJsonFromRows(rows) {
            var merged = [];
            if (!rows || !rows.length) { return ''; }
            for (var i = 0; i < rows.length; i++) {
              var row = rows[i];
              if (!row) { continue; }
              try {
                if (row.orphan === 1 || row.orphan === true) { continue; }
                var emoji = str(row.reactionText) ||
                  str(row.aggregateEmoji || row.emoji);
                if (!emoji) { continue; }
                var sender = str(
                  row.senderUserJid || row.sender || row.jid
                );
                var found = null;
                for (var j = 0; j < merged.length; j++) {
                  if (merged[j].emoji === emoji) { found = merged[j]; break; }
                }
                if (!found) {
                  found = { emoji: emoji, senders: [] };
                  merged.push(found);
                }
                if (sender && found.senders.indexOf(sender) < 0) {
                  found.senders.push(sender);
                }
              } catch (e) {}
            }
            if (!merged.length) { return ''; }
            return JSON.stringify(merged);
          }

          function reactionsJsonFromAggregate(agg) {
            var out = [];
            if (!agg) { return ''; }
            try {
              var entries = [];
              if (agg.reactions && typeof agg.reactions.length === 'number') {
                entries = agg.reactions;
              } else if (agg.length !== undefined && agg.length) {
                for (var i = 0; i < agg.length; i++) { entries.push(agg[i]); }
              } else {
                entries.push(agg);
              }
              for (var k = 0; k < entries.length; k++) {
                var entry = entries[k];
                var emoji = reactionTextOf(entry);
                if (!emoji) { continue; }
                out.push({
                  emoji: emoji,
                  senders: reactionSendersOf(entry)
                });
              }
            } catch (e) {}
            return out.length ? JSON.stringify(out) : '';
          }

          async function fetchReactionsForIds(ids) {
            var map = {};
            var ok = false;
            if (!ids || !ids.length) { return { ok: true, map: map }; }
            for (var i = 0; i < ids.length; i++) { map[ids[i]] = ''; }
            try {
              var db = window.require ? window.require('WAWebDBGetReactions') : null;
              if (db && typeof db.getAllReactionsFromParentMsgs === 'function') {
                var rows = await db.getAllReactionsFromParentMsgs(ids);
                var grouped = {};
                if (rows && rows.length) {
                  for (var r = 0; r < rows.length; r++) {
                    var parent = str(rows[r] && rows[r].parentMsgKey);
                    if (!parent) { continue; }
                    if (!grouped[parent]) { grouped[parent] = []; }
                    grouped[parent].push(rows[r]);
                  }
                }
                for (var m = 0; m < ids.length; m++) {
                  var id = ids[m];
                  map[id] = grouped[id] ? reactionsJsonFromRows(grouped[id]) : '';
                }
                ok = true;
              } else if (db && typeof db.getReactions === 'function') {
                for (var n = 0; n < ids.length; n++) {
                  var mid = ids[n];
                  try {
                    var agg = await db.getReactions(mid);
                    map[mid] = reactionsJsonFromAggregate(agg);
                  } catch (e) {
                    map[mid] = '';
                  }
                }
                ok = true;
              }
            } catch (e) { ok = false; }
            return { ok: ok, map: map };
          }

          function reactionsOf(msg) {
           try {
            if (!msg) { return ''; }
            var id = '';
            try { id = str(msg.id); } catch (e) {}
            if (id && hasOwnProp(reactionCache, id)) {
              return reactionCache[id];
            }
            var entries = reactionEntriesOf(msg);
            if (!entries.length) {
              try {
                var reactionText = msg.reactionText;
                if (reactionText) {
                  entries.push({ emoji: str(reactionText), senders: [] });
                }
              } catch (e) {}
            }
            if (!entries.length && id) {
              try {
                var cols = window.__WAVI_COLS__;
                var reactions = cols && cols.Reactions;
                if (reactions) {
                  var holder = null;
                  if (typeof reactions.get === 'function') {
                    try { holder = reactions.get(msg.id) || reactions.get(id); } catch (e) {}
                  }
                  if (!entries.length && typeof reactions.getAggregateEmojiAndSender === 'function') {
                    try {
                      var agg = reactions.getAggregateEmojiAndSender(id);
                      if (agg) {
                        var emoji = reactionTextOf(agg);
                        if (emoji) {
                          entries.push({ emoji: emoji, senders: reactionSendersOf(agg) });
                        } else if (agg.length !== undefined && agg.length) {
                          for (var a = 0; a < agg.length; a++) {
                            var item = agg[a];
                            var em = reactionTextOf(item);
                            if (em) { entries.push({ emoji: em, senders: reactionSendersOf(item) }); }
                          }
                        }
                      }
                    } catch (e) {}
                  }
                  if (!entries.length && holder) {
                    entries = reactionEntriesOf(holder);
                  }
                  if (!entries.length && typeof reactions.getModelsArray === 'function') {
                    var holders = reactions.getModelsArray() || [];
                    for (var i = 0; i < holders.length; i++) {
                      var h = holders[i];
                      var key = str(h && (h.msgKey || h.parentKey || h.id));
                      if (key && (key === id || key.indexOf(id) === 0)) {
                        var found = reactionEntriesOf(h);
                        if (!found.length) {
                          var directEmoji = reactionTextOf(h);
                          if (directEmoji) {
                            found.push({
                              emoji: directEmoji,
                              senders: reactionSendersOf(h)
                            });
                          }
                        }
                        entries = found;
                        if (entries.length) { break; }
                      }
                    }
                  }
                }
              } catch (e) {}
            }
            if (!entries.length) { return ''; }
            var merged = [];
            for (var k = 0; k < entries.length; k++) {
              var e2 = entries[k];
              var found = null;
              for (var m = 0; m < merged.length; m++) {
                if (merged[m].emoji === e2.emoji) { found = merged[m]; break; }
              }
              if (found) {
                found.senders = found.senders.concat(e2.senders);
              } else {
                merged.push({ emoji: e2.emoji, senders: e2.senders.slice() });
              }
            }
            var json = JSON.stringify(merged);
            if (id) { reactionCache[id] = json; }
            return json;
           } catch (e) { return ''; }
          }

          function serializeMessage(msg, fallbackChatId, reactionsOverride) {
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
                body: messageDisplayBody(msg, type, null),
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
                mediaSize: Number(msg.size || md.size || ci.size || 0),
                reactions: reactionsOverride !== undefined
                  ? reactionsOverride
                  : reactionsOf(msg)
              };
            } catch (e) { return null; }
          }

          function postMessage(msg, event) {
            try {
              if (!msg) { return false; }
              var chatId = str(msg && msg.id && msg.id.remote);
              var msgId = str(msg && msg.id);
              if (!msgId || !chatId) { return false; }
              var ev = event || 'add';
              var seq = (reactionPostSeq[msgId] || 0) + 1;
              reactionPostSeq[msgId] = seq;
              var hasRx = false;
              try { hasRx = !!msg.hasReaction; } catch (e) {}
              if (!hasRx) {
                reactionCache[msgId] = '';
                var immediate = serializeMessage(msg, chatId, '');
                if (immediate && immediate.id && immediate.chatId) {
                  post({ type: 'message', event: ev, data: immediate });
                  return true;
                }
                return false;
              }
              var publish = async function () {
                var fetched = await fetchReactionsForIds([msgId]);
                var override = '';
                if (fetched.ok) {
                  override = hasOwnProp(fetched.map, msgId)
                    ? fetched.map[msgId] : '';
                  reactionCache[msgId] = override;
                  if (!override) {
                    await new Promise(function (resolve) {
                      setTimeout(resolve, 250);
                    });
                    var retry = await fetchReactionsForIds([msgId]);
                    if (retry.ok) {
                      override = hasOwnProp(retry.map, msgId)
                        ? retry.map[msgId] : '';
                      reactionCache[msgId] = override;
                    }
                  }
                } else {
                  override = reactionsOf(msg);
                }
                if (reactionPostSeq[msgId] !== seq) { return; }
                var m = serializeMessage(msg, chatId, override);
                if (m && m.id && m.chatId) {
                  post({ type: 'message', event: ev, data: m });
                }
              };
              publish();
              return true;
            } catch (e) { return false; }
          }

          var lastCallsJson = null;
          function callsSnapshot(cols) {
            try {
              var arr = cols.Chat ? (cols.Chat.getModelsArray() || []) : [];
              var out = [];
              for (var i = 0; i < arr.length; i++) {
                var chat = arr[i];
                var msgs = chat && chat.msgs && chat.msgs.getModelsArray
                  ? (chat.msgs.getModelsArray() || []) : [];
                var chatInfo = null;
                for (var j = 0; j < msgs.length; j++) {
                  var msg = msgs[j];
                  if (!msg || (str(msg.type) || '') !== 'call_log') { continue; }
                  var id = str(msg.id);
                  if (!id) { continue; }
                  if (!chatInfo) { chatInfo = serializeChat(chat, cols) || {}; }
                  var chatId = str(chat.id);
                  var fromMe = !!(msg.id && msg.id.fromMe);
                  var outcome = str(msg.callOutcome) ||
                    str(msg.__x_callOutcome) || '';
                  var duration = Number(msg.callDuration || 0);
                  if (!isFinite(duration) || duration < 0) { duration = 0; }
                  var timestamp = Number(msg.t) || 0;
                  out.push({
                    id: id,
                    chatId: chatId,
                    chatName: chatInfo.name || str(chat.name) || chatId,
                    isGroup: !!chatInfo.isGroup,
                    outgoing: fromMe,
                    isVideo: !!(msg.isVideoCall || msg.__x_isVideoCall),
                    outcome: outcome,
                    durationSeconds: Math.round(duration),
                    timestamp: timestamp
                  });
                }
              }
              out.sort(function (a, b) { return b.timestamp - a.timestamp; });
              var json = JSON.stringify(out);
              if (json !== lastCallsJson) {
                lastCallsJson = json;
                post({ type: 'calls', data: out });
              }
            } catch (e) {
              post({ type: 'error', error: 'calls: ' + (e && e.message ? e.message : e) });
            }
          }

          function chatsSnapshot(cols) {
            try {
              var arr = cols.Chat.getModelsArray() || [];
              var favorites = favoriteChatIds(cols);
              var out = [];
              var seen = {};
              for (var i = 0; i < arr.length; i++) {
                var c = serializeChat(arr[i], cols, favorites);
                if (c && c.id && !seen[c.id]) {
                  seen[c.id] = true;
                  out.push(c);
                }
              }
              try {
                var nls = cols.WAWebNewsletterCollection &&
                  typeof cols.WAWebNewsletterCollection.getModelsArray === 'function'
                  ? (cols.WAWebNewsletterCollection.getModelsArray() || []) : [];
                for (var k = 0; k < nls.length; k++) {
                  var nc = serializeChat(nls[k], cols, favorites);
                  if (nc && nc.id && !seen[nc.id]) {
                    seen[nc.id] = true;
                    out.push(nc);
                  }
                }
              } catch (e) {}
              var json = JSON.stringify(out);
              if (json !== lastChatsJson) {
                lastChatsJson = json;
                post({ type: 'chats', data: out });
              }
              callsSnapshot(cols);
              prefetchAvatars(cols);
            } catch (e) {
              post({ type: 'error', error: 'chats: ' + (e && e.message ? e.message : e) });
            }
          }

          var lastChatListsJson = null;
          function serializeLabel(label, index) {
            try {
              var raw = null;
              if (label && typeof label.serialize === 'function') {
                try { raw = label.serialize(); } catch (e) { raw = null; }
              }
              if (raw && typeof raw === 'object') {
                var rawId = str(raw.id);
                if (rawId) {
                  return {
                    id: rawId,
                    name: str(raw.name) || rawId,
                    colorIndex: safeNumber(raw.colorIndex, 0),
                    count: safeNumber(raw.count, 0),
                    chatCount: safeNumber(raw.chatCount, 0),
                    orderIndex: safeNumber(raw.orderIndex, index),
                    isActive: raw.isActive !== false,
                    type: safeNumber(raw.type, 5),
                    isImmutable: !!raw.isImmutable
                  };
                }
              }
              var id = str(label && (label.id || label.__x_id));
              if (!id) { return null; }
              return {
                id: id,
                name: str(label.__x_name || label.name) || id,
                colorIndex: safeNumber(label.__x_colorIndex || label.colorIndex, 0),
                count: safeNumber(label.__x_count || label.count, 0),
                chatCount: safeNumber(label.__x_chatCount || label.chatCount, 0),
                orderIndex: safeNumber(
                  label.__x_orderIndex !== undefined
                    ? label.__x_orderIndex : label.orderIndex, index
                ),
                isActive: (label.__x_isActive !== undefined
                  ? label.__x_isActive : label.isActive) !== false,
                type: safeNumber(label.__x_type !== undefined
                  ? label.__x_type : label.type, 5),
                isImmutable: !!(label.__x_isImmutable || label.isImmutable)
              };
            } catch (e) {
              return null;
            }
          }

          function chatListsSnapshot(cols) {
            try {
              var out = [];
              var arr = cols && cols.Label && typeof cols.Label.getModelsArray === 'function'
                ? (cols.Label.getModelsArray() || []) : [];
              for (var i = 0; i < arr.length; i++) {
                var item = serializeLabel(arr[i], i);
                if (item) { out.push(item); }
              }
              out.sort(function (a, b) {
                return (a.orderIndex || 0) - (b.orderIndex || 0) ||
                  (a.name || '').localeCompare(b.name || '');
              });
              var json = JSON.stringify(out);
              if (json !== lastChatListsJson) {
                lastChatListsJson = json;
                post({ type: 'chat-lists', data: out });
              }
            } catch (e) {
              post({
                type: 'error',
                error: 'chat-lists: ' + (e && e.message ? e.message : e)
              });
            }
          }

          var messageSnapshotRequests = {};
          async function messagesSnapshot(cols, chatId, limit) {
            try {
              messageSnapshotRequests[chatId] = limit || 50;
              var seq = (messageSnapshotSeq[chatId] || 0) + 1;
              messageSnapshotSeq[chatId] = seq;
              var chat = findChat(cols, chatId);
              if (!chat) { return; }
              var msgs = chat.msgs;
              var list = msgs && msgs.getModelsArray ? msgs.getModelsArray() : [];
              var start = Math.max(0, list.length - (limit || 50));
              var idsToFetch = [];
              var hasReactionById = {};
              for (var f = start; f < list.length; f++) {
                var mid = str(list[f] && list[f].id);
                if (!mid) { continue; }
                var hasRx = false;
                try { hasRx = !!list[f].hasReaction; } catch (e) {}
                hasReactionById[mid] = hasRx;
                if (hasRx) { idsToFetch.push(mid); }
              }
              var fetched = idsToFetch.length
                ? await fetchReactionsForIds(idsToFetch)
                : { ok: true, map: {} };
              if (messageSnapshotSeq[chatId] !== seq) { return; }
              var out = [];
              for (var j = start; j < list.length; j++) {
                var item = list[j];
                var itemId = str(item && item.id);
                var override;
                if (!hasReactionById[itemId]) {
                  override = '';
                  if (itemId) { reactionCache[itemId] = ''; }
                } else if (fetched.ok) {
                  override = hasOwnProp(fetched.map, itemId)
                    ? fetched.map[itemId] : '';
                  if (itemId) { reactionCache[itemId] = override; }
                } else {
                  override = reactionsOf(item);
                }
                var m = serializeMessage(item, chatId, override);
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
            try {
              if (chatId && chatId.slice(-11) === '@newsletter' &&
                  cols.WAWebNewsletterCollection &&
                  typeof cols.WAWebNewsletterCollection.getModelsArray === 'function') {
                var nls = cols.WAWebNewsletterCollection.getModelsArray() || [];
                for (var j = 0; j < nls.length; j++) {
                  if (str(nls[j].id) === chatId) { return nls[j]; }
                }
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

          async function findMessageAny(cols, chatId, messageId) {
            var msg = findMessage(cols, chatId, messageId);
            if (msg) { return msg; }
            try {
              if (cols.Msg && typeof cols.Msg.getMessagesById === 'function') {
                var result = await cols.Msg.getMessagesById([messageId]);
                var list = result && result.messages ? result.messages : [];
                if (list.length) { return list[0]; }
              }
            } catch (e) {}
            try {
              var statuses = cols.Status && cols.Status.getModelsArray
                ? cols.Status.getModelsArray() : [];
              for (var i = 0; i < statuses.length; i++) {
                var st = statuses[i];
                if (st && st.msgs) {
                  if (typeof st.msgs.get === 'function') {
                    var direct = st.msgs.get(messageId);
                    if (direct) { return direct; }
                  }
                  var smsgs = st.msgs.getModelsArray ? st.msgs.getModelsArray() : [];
                  for (var j = 0; j < smsgs.length; j++) {
                    if (str(smsgs[j].id) === messageId) { return smsgs[j]; }
                  }
                }
              }
            } catch (e) {}
            return null;
          }

          function markChatRead(chatId) {
            var cols = window.__WAVI_COLS__;
            if (!cols) { return; }
            var chat = findChat(cols, chatId);
            if (!chat) { return; }
            function refresh() {
              setTimeout(function () {
                try { chatsSnapshot(cols); } catch (e) {}
              }, 450);
            }
            try {
              var mod = window.require('WAWebUpdateUnreadChatAction');
              var result = null;
              if (mod && typeof mod.sendSeen === 'function') {
                result = mod.sendSeen({ chat: chat, afterAvailable: false });
              } else if (mod && typeof mod.markSeen === 'function') {
                result = mod.markSeen(chat);
              } else if (typeof chat.markRead === 'function') {
                result = chat.markRead();
              }
              if (result && typeof result.then === 'function') {
                result.then(refresh, refresh);
              } else {
                refresh();
              }
            } catch (e) {
              refresh();
            }
          }

          function sendErrorText(e) {
            if (!e) { return 'unknown error'; }
            if (e.message) { return String(e.message); }
            return String(e);
          }

          function mediaError(chatId, messageId, requestId, error) {
            post({
              type: 'media-error',
              chatId: chatId,
              messageId: messageId,
              requestId: requestId,
              error: error || 'download failed'
            });
          }

          function findStatusMessage(cols, messageId) {
            try {
              var arr = cols.Status ? cols.Status.getModelsArray() || [] : [];
              for (var i = 0; i < arr.length; i++) {
                var status = arr[i];
                var msgs = status && status.msgs && status.msgs.getModelsArray
                  ? status.msgs.getModelsArray() : [];
                for (var j = 0; j < msgs.length; j++) {
                  if (str(msgs[j].id) === messageId) { return msgs[j]; }
                }
              }
            } catch (e) {}
            return null;
          }

          async function downloadMedia(chatId, messageId, requestId) {
            var cols = window.__WAVI_COLS__;
            if (!cols) {
              mediaError(chatId, messageId, requestId, 'store not ready');
              return;
            }
            var msg = findStatusMessage(cols, messageId) ||
              findMessage(cols, chatId, messageId);
            if (!msg) {
              try { msg = await findMessageAny(cols, chatId, messageId); } catch (e) {}
            }
            if (!msg) {
              mediaError(chatId, messageId, requestId, 'message not found');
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
              mediaError(chatId, messageId, requestId, 'unsupported media');
              return;
            }
            var md = msg.mediaData || msg.__x_mediaData || {};
            var ci = mediaContentInfo(msg);
            var mime = str(msg.mimetype) || str(md.mimetype) || str(ci.mimetype);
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
              mediaError(chatId, messageId, requestId, 'download API unavailable');
              return;
            }
            post({
              type: 'media-start',
              chatId: chatId,
              messageId: messageId,
              requestId: requestId,
              mimeType: mime,
              size: Number(msg.size || md.size || ci.size || 0)
            });
            try {
              dm.downloadAndMaybeDecrypt({
                directPath: str(msg.directPath) || str(md.directPath) || str(ci.directPath),
                encFilehash: str(msg.encFilehash) || str(md.encFilehash) ||
                  str(ci.encFilehash),
                filehash: str(msg.filehash) || str(md.filehash) || str(ci.filehash),
                mediaKey: str(msg.mediaKey) || str(md.mediaKey) || str(ci.mediaKey),
                mimetype: mime,
                type: mediaType,
                signal: new AbortController().signal,
                userDownloadAttemptCount: 0,
                downloadQpl: qpl
              }).then(function (buffer) {
                var size = buffer && (buffer.byteLength || buffer.size || 0);
                if (!size) {
                  mediaError(chatId, messageId, requestId, 'empty media');
                  return;
                }
                var reader = new FileReader();
                reader.onload = function () {
                  var data = String(reader.result || '');
                  var comma = data.indexOf(',');
                  var base64 = comma >= 0 ? data.slice(comma + 1) : data;
                  if (!base64) {
                    mediaError(chatId, messageId, requestId, 'empty media');
                    return;
                  }
                  var offset = 0;
                  function next() {
                    if (offset >= base64.length) {
                      post({
                        type: 'media-end',
                        chatId: chatId,
                        messageId: messageId,
                        requestId: requestId
                      });
                      return;
                    }
                    var part = base64.slice(offset, offset + 65536);
                    offset += part.length;
                    post({
                      type: 'media-chunk',
                      chatId: chatId,
                      messageId: messageId,
                      requestId: requestId,
                      data: part
                    });
                    setTimeout(next, 0);
                  }
                  next();
                };
                reader.onerror = function () {
                  mediaError(chatId, messageId, requestId, 'encode failed');
                };
                reader.readAsDataURL(new Blob([buffer]));
              }, function (e) {
                mediaError(chatId, messageId, requestId, sendErrorText(e));
              });
            } catch (e) {
              mediaError(chatId, messageId, requestId, sendErrorText(e));
            }
          }

          function callCapability() {
            var cap = {
              available: false,
              calling: false,
              download: false,
              unsupported: true,
              group: false,
              sab: typeof SharedArrayBuffer !== 'undefined',
              reason: ''
            };
            try {
              var g = window.require('WAWebVoipGatingUtils');
              cap.calling = typeof g.isCallingEnabled === 'function'
                ? !!g.isCallingEnabled() : false;
              cap.download = typeof g.isVoipDownloadEnabled === 'function'
                ? !!g.isVoipDownloadEnabled() : false;
              cap.unsupported = typeof g.isUnsupportedBrowserForWebCalling === 'function'
                ? !!g.isUnsupportedBrowserForWebCalling() : true;
              cap.reason = typeof g.getUnsupportedBrowserReason === 'function'
                ? String(g.getUnsupportedBrowserReason() || '') : '';
              cap.group = typeof g.isWebGroupCallingUsable === 'function'
                ? !!g.isWebGroupCallingUsable() : false;
            } catch (e) {
              cap.reason = sendErrorText(e);
            }
            cap.available = cap.calling && !cap.unsupported;
            if (!cap.available && !cap.reason) {
              cap.reason = cap.sab ? 'calling_disabled' : 'missing_shared_array_buffer';
            }
            return cap;
          }

          var lastCallCapabilityJson = null;
          function postCallCapability() {
            var data = callCapability();
            var json = JSON.stringify(data);
            if (json === lastCallCapabilityJson) { return; }
            lastCallCapabilityJson = json;
            post({ type: 'call-capability', data: data });
          }

          var callTracker = {
            lastCallId: '',
            connectedAt: 0,
            lastJson: '',
            endedPosted: false,
            pendingSince: 0,
            pendingChatId: ''
          };

          function callStateName(call) {
            var state = null;
            try {
              state = call && typeof call.getState === 'function'
                ? call.getState() : (call ? call.state : null);
            } catch (e) {}
            if (typeof state === 'string') { return state; }
            var names = {
              0: 'None',
              1: 'Calling',
              2: 'PreacceptReceived',
              3: 'ReceivedCall',
              4: 'AcceptSent',
              5: 'AcceptReceived',
              6: 'CallActive',
              7: 'CallActiveElseWhere',
              8: 'ReceivedCallWithoutOffer',
              9: 'Rejoining',
              10: 'Link',
              11: 'ConnectedLonely',
              12: 'PreCalling',
              13: 'CallStateEnding',
              14: 'CallBCallStarting'
            };
            return names[state] || String(state);
          }

          function callPhaseOf(call) {
            var state = callStateName(call);
            if (state === 'Calling' || state === 'PreCalling') { return 'outgoing'; }
            if (state === 'PreacceptReceived' || state === 'ReceivedCall' ||
                state === 'ReceivedCallWithoutOffer') { return 'incoming'; }
            if (state === 'AcceptSent' || state === 'AcceptReceived' ||
                state === 'Rejoining' || state === 'ConnectedLonely' ||
                state === 'CallBCallStarting' || state === 'Link') { return 'connecting'; }
            if (state === 'CallActive') { return 'active'; }
            if (state === 'CallStateEnding' || state === 'CallActiveElseWhere' ||
                state === 'None') { return 'ended'; }
            return 'unknown';
          }

          function callPeerId(call) {
            try {
              if (call && call.peerJid) { return str(call.peerJid); }
            } catch (e) {}
            return '';
          }

          function callPeerName(peerId) {
            var cols = window.__WAVI_COLS__;
            var chat = findChat(cols, peerId);
            if (chat) {
              var name = str(chat.name) || str(chat.formattedTitle) ||
                str(chat.contact && chat.contact.name);
              if (name) { return name; }
            }
            try {
              var contact = cols && cols.Contact && cols.Contact.get
                ? cols.Contact.get(peerId) : null;
              if (contact) {
                var contactName = str(contact.name) || str(contact.pushname) ||
                  str(contact.formattedName) || str(contact.shortName);
                if (contactName) { return contactName; }
              }
            } catch (e) {}
            return String(peerId || '').split('@')[0];
          }

          function callPayload(phase, call, error) {
            var cap = callCapability();
            var callId = str(call && call.id) || callTracker.lastCallId;
            var peerId = callPeerId(call);
            var outgoing = !!(call && call.outgoing);
            var isVideo = !!(call && call.isVideo);
            var muted = false;
            try { muted = !!(call && call.selfMicMuted); } catch (e) {}
            if (phase === 'incoming') { outgoing = false; }
            if (phase === 'active') {
              if (!callTracker.connectedAt || callTracker.lastCallId !== callId) {
                callTracker.connectedAt = Date.now();
              }
            }
            return {
              phase: phase || 'idle',
              available: cap.available,
              reason: cap.reason,
              callId: callId,
              chatId: peerId || callTracker.pendingChatId,
              peerName: callPeerName(peerId),
              outgoing: outgoing,
              isVideo: isVideo,
              muted: muted,
              connectedAt: callTracker.connectedAt,
              error: error || ''
            };
          }

          function postCallState(phase, call, error) {
            var data = callPayload(phase, call, error);
            var json = JSON.stringify(data);
            if (json === callTracker.lastJson) { return; }
            callTracker.lastJson = json;
            post({ type: 'call', data: data });
          }

          function postCallFailure(error) {
            callTracker.pendingSince = 0;
            callTracker.pendingChatId = '';
            postCallState('failed', null, error || 'call failed');
          }

          function activeCallModel() {
            try {
              var coll = window.require('WAWebCallCollection');
              return coll.activeCall || null;
            } catch (e) {
              return null;
            }
          }

          function pollCallState() {
            if (!window.__WAVI_COLS__) { return; }
            postCallCapability();
            var call = activeCallModel();
            if (!call) {
              if (callTracker.lastCallId && !callTracker.endedPosted) {
                callTracker.endedPosted = true;
                postCallState('ended', null, '');
                callTracker.lastCallId = '';
                callTracker.connectedAt = 0;
              } else if (callTracker.pendingSince > 0 &&
                  Date.now() - callTracker.pendingSince > 12000) {
                postCallFailure('call did not start');
              }
              return;
            }
            var callId = str(call.id);
            if (callId !== callTracker.lastCallId) {
              callTracker.lastCallId = callId;
              callTracker.connectedAt = 0;
              callTracker.endedPosted = false;
              callTracker.lastJson = '';
            }
            callTracker.pendingSince = 0;
            callTracker.pendingChatId = '';
            var phase = callPhaseOf(call);
            if (phase === 'ended') {
              if (!callTracker.endedPosted) {
                callTracker.endedPosted = true;
                postCallState('ended', call, '');
              }
              callTracker.lastCallId = '';
              callTracker.connectedAt = 0;
              return;
            }
            postCallState(phase, call, '');
          }

          function callWid(chat) {
            try {
              var factory = window.require('WAWebWidFactory');
              if (factory && typeof factory.createWidFromWidLike === 'function') {
                return factory.createWidFromWidLike(chat.id);
              }
              if (factory && typeof factory.createWid === 'function') {
                return factory.createWid(str(chat.id));
              }
            } catch (e) {}
            return chat.id;
          }

          async function startCall(chatId, isVideo) {
            var cap = callCapability();
            if (!cap.available) {
              postCallFailure(cap.reason || 'calling unavailable');
              return;
            }
            var cols = window.__WAVI_COLS__;
            if (!cols) {
              postCallFailure('store not ready');
              return;
            }
            var chat = findChat(cols, chatId);
            if (!chat) {
              postCallFailure('chat not found');
              return;
            }
            if (chat.isGroup) {
              postCallFailure('group calling unavailable');
              return;
            }
            var peerName = str(chat.name) || str(chat.id).split('@')[0];
            callTracker.lastCallId = '';
            callTracker.connectedAt = 0;
            callTracker.endedPosted = false;
            callTracker.lastJson = '';
            callTracker.pendingSince = Date.now();
            callTracker.pendingChatId = chatId;
            post({
              type: 'call',
              data: {
                phase: 'outgoing',
                available: true,
                reason: '',
                callId: '',
                chatId: chatId,
                peerName: peerName,
                outgoing: true,
                isVideo: !!isVideo,
                muted: false,
                connectedAt: 0,
                error: ''
              }
            });
            try {
              var stackMod = window.require('WAWebVoipStackInterface');
              if (stackMod && typeof stackMod.getVoipStackInterface === 'function') {
                var stack = await stackMod.getVoipStackInterface();
                if (!stack) {
                  postCallFailure('voip stack unavailable');
                  return;
                }
              }
              var startMod = window.require('WAWebVoipStartCall');
              if (!startMod || typeof startMod.startWAWebVoipCall !== 'function') {
                postCallFailure('call API unavailable');
                return;
              }
              await startMod.startWAWebVoipCall(
                callWid(chat),
                !!isVideo,
                8,
                5,
                null,
                { entryTrust: 'user_gesture' }
              );
            } catch (e) {
              postCallFailure(sendErrorText(e));
            }
          }

          async function getActiveVoipStack() {
            var mod = window.require('WAWebVoipStackInterface');
            if (!mod || typeof mod.getVoipStackInterface !== 'function') {
              throw new Error('voip stack unavailable');
            }
            var stack = await mod.getVoipStackInterface();
            if (!stack) { throw new Error('voip stack unavailable'); }
            return stack;
          }

          async function acceptCall() {
            try {
              var cap = callCapability();
              if (!cap.available) { throw new Error(cap.reason || 'calling unavailable'); }
              var call = activeCallModel();
              if (!call) { throw new Error('no active call'); }
              var stack = await getActiveVoipStack();
              await stack.acceptCall(true, !!call.isVideo);
              pollCallState();
            } catch (e) {
              postCallState('failed', activeCallModel(), sendErrorText(e));
            }
          }

          async function rejectCall() {
            try {
              var call = activeCallModel();
              if (!call) { throw new Error('no active call'); }
              var stack = await getActiveVoipStack();
              try { call.userEndedCall = true; } catch (e) {}
              if (typeof stack.rejectCallWithEndReason === 'function') {
                await stack.rejectCallWithEndReason(2);
              } else if (typeof stack.rejectCall === 'function') {
                await stack.rejectCall();
              } else {
                throw new Error('reject API unavailable');
              }
              pollCallState();
            } catch (e) {
              postCallState('failed', activeCallModel(), sendErrorText(e));
            }
          }

          async function endCall() {
            try {
              var call = activeCallModel();
              if (!call) { return; }
              var stack = await getActiveVoipStack();
              try { call.userEndedCall = true; } catch (e) {}
              await stack.endCall(2, true);
              pollCallState();
            } catch (e) {
              console.log('WAVI end call retry needed: ' + sendErrorText(e));
            }
          }

          async function setCallMuted(muted) {
            try {
              var call = activeCallModel();
              if (!call) { throw new Error('no active call'); }
              var stack = await getActiveVoipStack();
              var status = await stack.setCallMute(!!muted);
              if (status) { throw new Error('mute failed: ' + status); }
              pollCallState();
            } catch (e) {
              postCallState('failed', activeCallModel(), sendErrorText(e));
            }
          }

          async function sendText(chatId, text, quotedMessageId, requestId) {
            var value = String(text == null ? '' : text);
            if (!value.trim()) {
              post({
                type: 'send-result',
                chatId: chatId,
                ok: false,
                error: 'empty message',
                requestId: requestId
              });
              return;
            }
            var cols = window.__WAVI_COLS__;
            if (!cols) {
              post({
                type: 'send-result',
                chatId: chatId,
                ok: false,
                error: 'store not ready',
                requestId: requestId
              });
              return;
            }
            var chat = findChat(cols, chatId);
            if (!chat) {
              post({
                type: 'send-result',
                chatId: chatId,
                ok: false,
                error: 'chat not found',
                requestId: requestId
              });
              return;
            }
            var options = {};
            if (quotedMessageId) {
              var quoted = await findMessageAny(cols, chatId, quotedMessageId);
              if (!quoted) {
                post({
                  type: 'send-result',
                  chatId: chatId,
                  ok: false,
                  error: 'quoted message not found',
                  requestId: requestId
                });
                return;
              }
              options.quotedMsg = quoted;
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
                messageId: messageId,
                requestId: requestId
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
                handle(mod.sendTextMsgToChat(chat, value, options));
                return;
              }
            } catch (e) {}
            try {
              if (typeof chat.sendMessage === 'function') {
                handle(chat.sendMessage(value, options));
                return;
              }
            } catch (e) {}
            finish(false, 'send API unavailable');
          }

          function postActionResult(action, chatId, messageId, ok, error) {
            post({
              type: 'action-result',
              action: action,
              chatId: chatId,
              messageId: messageId,
              ok: !!ok,
              error: error || ''
            });
          }

          var forwardApiPromise = null;

          function ensureForwardApi() {
            if (forwardApiPromise) { return forwardApiPromise; }
            forwardApiPromise = (async function () {
              var loadable = null;
              try { loadable = window.require('WAWebForwardMessageFlowLoadable'); } catch (e) {}
              if (loadable && typeof loadable.requireBundle === 'function') {
                try { await loadable.requireBundle(); } catch (e) {}
              }
              var forward = window.require('WAWebForwardMessagesToChat');
              if (!forward || typeof forward.forwardMessagesToChats !== 'function') {
                throw new Error('forward API unavailable');
              }
              return forward;
            })();
            forwardApiPromise.catch(function () { forwardApiPromise = null; });
            return forwardApiPromise;
          }

          async function forwardMessage(chatId, messageId, targetChatId) {
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { throw new Error('store not ready'); }
              var msg = await findMessageAny(cols, chatId, messageId);
              if (!msg) { throw new Error('message not found'); }
              var target = findChat(cols, targetChatId);
              if (!target) { throw new Error('target chat not found'); }
              var forward = await ensureForwardApi();
              await forward.forwardMessagesToChats({
                msgs: [msg],
                chats: [target],
                includeCaption: true
              });
              postActionResult('forward', chatId, messageId, true, '');
            } catch (e) {
              postActionResult('forward', chatId, messageId, false, sendErrorText(e));
            }
          }

          async function refreshMessageReactions(cols, chatId, messageId) {
            try {
              var msg = await findMessageAny(cols, chatId, messageId);
              if (!msg) { return; }
              var fetched = await fetchReactionsForIds([messageId]);
              var override = '';
              if (fetched.ok) {
                override = hasOwnProp(fetched.map, messageId)
                  ? fetched.map[messageId] : '';
                if (!override) {
                  var hasRx = false;
                  try { hasRx = !!msg.hasReaction; } catch (e) {}
                  if (hasRx) {
                    await new Promise(function (resolve) {
                      setTimeout(resolve, 200);
                    });
                    var retry = await fetchReactionsForIds([messageId]);
                    if (retry.ok) {
                      override = hasOwnProp(retry.map, messageId)
                        ? retry.map[messageId] : '';
                    }
                  }
                }
              } else {
                override = reactionsOf(msg);
              }
              reactionCache[messageId] = override;
              var m = serializeMessage(msg, chatId, override);
              if (m && m.id && m.chatId) {
                post({ type: 'message', event: 'change', data: m });
              }
            } catch (e) {}
          }

          async function reactMessage(chatId, messageId, reaction) {
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { throw new Error('store not ready'); }
              var msg = await findMessageAny(cols, chatId, messageId);
              if (!msg) { throw new Error('message not found'); }
              var mod = window.require('WAWebSendReactionMsgAction');
              if (!mod || typeof mod.sendReactionToMsg !== 'function') {
                throw new Error('reaction API unavailable');
              }
              await mod.sendReactionToMsg(msg, String(reaction == null ? '' : reaction));
              postActionResult('react', chatId, messageId, true, '');
              await refreshMessageReactions(cols, chatId, messageId);
              setTimeout(function () {
                try {
                  if (messageSnapshotRequests[chatId] !== undefined) {
                    messagesSnapshot(cols, chatId, messageSnapshotRequests[chatId]);
                  }
                } catch (e) {}
                try { statusesSnapshot(cols); } catch (e) {}
              }, 400);
            } catch (e) {
              postActionResult('react', chatId, messageId, false, sendErrorText(e));
            }
          }

          async function deleteMessage(chatId, messageId, forEveryone) {
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { throw new Error('store not ready'); }
              var chat = findChat(cols, chatId);
              if (!chat) { throw new Error('chat not found'); }
              var msg = await findMessageAny(cols, chatId, messageId);
              if (!msg) { throw new Error('message not found'); }
              var mod = window.require('WAWebChatSendMessages');
              if (!mod) { throw new Error('delete API unavailable'); }
              if (forEveryone) {
                if (typeof mod.sendRevokeMsgs !== 'function') {
                  throw new Error('revoke API unavailable');
                }
                await mod.sendRevokeMsgs(
                  chat,
                  { type: 'message', list: [msg] },
                  false
                );
              } else {
                if (typeof mod.sendDeleteMsgs !== 'function') {
                  throw new Error('delete API unavailable');
                }
                await mod.sendDeleteMsgs({
                  chat_: chat,
                  clearMedia: false,
                  record: { type: 'message', list: [msg] }
                });
              }
              postActionResult('delete', chatId, messageId, true, '');
            } catch (e) {
              postActionResult('delete', chatId, messageId, false, sendErrorText(e));
            }
          }

          async function sendMedia(
            chatId, url, mime, fileName, caption, asVoice, asDocument, requestId
          ) {
            var cols = window.__WAVI_COLS__;
            if (!cols) {
              post({
                type: 'send-result',
                chatId: chatId,
                ok: false,
                error: 'store not ready',
                requestId: requestId
              });
              return;
            }
            var chat = findChat(cols, chatId);
            if (!chat) {
              post({
                type: 'send-result',
                chatId: chatId,
                ok: false,
                error: 'chat not found',
                requestId: requestId
              });
              return;
            }
            try {
              var response = await fetch(url, { cache: 'no-store' });
              if (!response.ok) {
                throw new Error('file read failed: HTTP ' + response.status);
              }
              var blob = await response.blob();
              var name = fileName || 'attachment';
              var type = mime || blob.type || 'application/octet-stream';
              var mediaKind = asVoice
                ? 'ptt'
                : type.indexOf('image/') === 0
                  ? 'image'
                  : type.indexOf('video/') === 0
                    ? 'video'
                    : type.indexOf('audio/') === 0
                      ? 'audio'
                      : 'document';
              var file = new File([blob], name, { type: type, lastModified: Date.now() });
              var opaqueMod = window.require('WAWebMediaOpaqueData');
              var prepMod = window.require('WAWebPrepRawMedia');
              if (!prepMod || typeof prepMod.prepRawMedia !== 'function') {
                throw new Error('media send API unavailable');
              }
              var opaque = await opaqueMod.createFromData(file, file.type);
              var rawOptions = {
                asDocument: !!asDocument,
                isPtt: !!asVoice,
                maxDimension: mediaKind === 'image' ? 1600 : undefined
              };
              var prep = prepMod.prepRawMedia(opaque, rawOptions);
              await prep.waitForPrep();
              var options = {
                caption: caption || '',
                isViewOnce: false,
                addEvenWhilePreparing: false,
                type: mediaKind
              };
              var result = prep.sendToChat.length === 1
                ? prep.sendToChat({ chat: chat, options: options })
                : prep.sendToChat(chat, options);
              if (result && typeof result.then === 'function') {
                await result;
              }
              post({
                type: 'send-result',
                chatId: chatId,
                ok: true,
                error: '',
                messageId: '',
                requestId: requestId
              });
            } catch (e) {
              post({
                type: 'send-result',
                chatId: chatId,
                ok: false,
                error: sendErrorText(e),
                requestId: requestId
              });
            }
          }

          var avatarFetchActive = 0;
          var avatarFetchQueue = [];
          var avatarFetchQueued = {};
          var avatarBatch = [];
          var avatarFlushTimer = null;

          function flushAvatarUpdates() {
            avatarFlushTimer = null;
            if (!avatarBatch.length) { return; }
            var data = avatarBatch;
            avatarBatch = [];
            post({ type: 'avatars', data: data });
          }

          function queueAvatarUpdate(id, url, fullUrl) {
            avatarBatch.push({
              id: id,
              avatarUrl: url || '',
              avatarFullUrl: fullUrl || url || ''
            });
            if (!avatarFlushTimer) {
              avatarFlushTimer = setTimeout(flushAvatarUpdates, 1200);
            }
          }

          function prefetchAvatars(cols) {
            try {
              if (!cols || !cols.Chat || !cols.Contact) { return; }
              if (typeof cols.Contact.get !== 'function') { return; }
              var arr = cols.Chat.getModelsArray() || [];
              for (var i = 0; i < arr.length; i++) {
                var chat = arr[i];
                var id = str(chat && chat.id);
                if (!id || avatarFetchQueued[id]) { continue; }
                var contact = contactOf(cols, chat);
                if (!contact) { continue; }
                if (avatarUrlOf(chat, contact, cols)) { continue; }
                if (avatarAttemptFresh(id)) { continue; }
                avatarFetchQueued[id] = true;
                avatarFetchQueue.push({ id: id, contact: contact });
              }
              pumpAvatarQueue(cols);
            } catch (e) {}
          }

          function pumpAvatarQueue(cols) {
            while (avatarFetchActive < 3 && avatarFetchQueue.length > 0) {
              startAvatarFetch(cols, avatarFetchQueue.shift());
            }
          }

          function startAvatarFetch(cols, item) {
            avatarFetchActive++;
            (async function () {
              var url = '';
              var fullUrl = '';
              try {
                var bridge = window.require('WAWebContactProfilePicThumbBridge');
                if (bridge && typeof bridge.requestProfilePicFromServer === 'function') {
                  var result = await Promise.race([
                    bridge.requestProfilePicFromServer(item.contact),
                    new Promise(function (resolve) {
                      setTimeout(function () { resolve(null); }, 10000);
                    })
                  ]);
                  if (result) {
                    fullUrl = str(result.eurl) || str(result.previewEurl);
                    url = str(result.previewEurl) || str(result.eurl);
                  }
                }
              } catch (e) {}
              avatarAttempts[item.id] = {
                at: Date.now(),
                url: url,
                fullUrl: fullUrl
              };
              saveAvatarAttempts();
              if (url || fullUrl) {
                queueAvatarUpdate(item.id, url || fullUrl, fullUrl || url);
              }
              delete avatarFetchQueued[item.id];
              avatarFetchActive--;
              pumpAvatarQueue(cols);
              if (avatarFetchActive === 0 && avatarFetchQueue.length === 0) {
                try { chatsSnapshot(cols); } catch (e) {}
              }
            })();
          }

          function looksBase64(value) {
            if (!value || value.length < 128) { return false; }
            var head = value.slice(0, 160).replace(/\s+/g, '');
            return /^[A-Za-z0-9+/=]+$/.test(head);
          }

          function statusItemOf(msg) {
            var type = str(msg.type) || 'chat';
            var body = str(msg.body);
            var caption = str(msg.caption);
            var text = '';
            var preview = '';
            if (type === 'chat' || type === 'text') {
              text = body;
            } else if (looksBase64(body)) {
              preview = body;
              text = caption;
            } else {
              preview = mediaPreview(msg, type);
              text = caption || (isMediaType(type) ? '' : body);
            }
            var viewed = false;
            try {
              var raw = typeof msg.viewed === 'function' ? msg.viewed() : msg.viewed;
              viewed = raw === true;
            } catch (e) {}
            var md = msg.mediaData || msg.__x_mediaData || {};
            var ci = mediaContentInfo(msg);
            var senderId = str(msg.author) ||
              str(msg.id && msg.id.participant) ||
              (str(msg.id && msg.id.remote) !== 'status@broadcast'
                ? str(msg.id && msg.id.remote) : '');
            return {
              id: str(msg.id),
              chatId: str(msg.id && msg.id.remote) || 'status@broadcast',
              senderId: senderId,
              type: type,
              text: text,
              preview: preview,
              caption: caption,
              mimeType: str(msg.mimetype) || str(md.mimetype) || str(ci.mimetype),
              mediaWidth: Number(msg.width || md.width || ci.width || 0),
              mediaHeight: Number(msg.height || md.height || ci.height || 0),
              mediaDuration: Number(msg.duration || md.duration || ci.duration || 0),
              mediaSize: Number(msg.size || md.size || ci.size || 0),
              timestamp: Number(msg.t) || 0,
              viewed: viewed
            };
          }

          function statusEntryOf(s, cols, idOverride, contactOverride) {
            var id = idOverride || str(s.id);
            var contact = contactOverride || null;
            if (!contact) {
              try {
                if (cols && cols.Contact && typeof cols.Contact.get === 'function') {
                  contact = cols.Contact.get(str(s.id));
                }
              } catch (e) {}
            }
            try { if (!contact && s && s.contact) { contact = s.contact; } } catch (e) {}
            var rawItems = [];
            try {
              rawItems = s && s.msgs && s.msgs.getModelsArray
                ? s.msgs.getModelsArray() : [];
            } catch (e) {}
            var items = [];
            var latest = Number(s && s.t) || 0;
            var unviewed = 0;
            for (var i = 0; i < rawItems.length; i++) {
              var item = statusItemOf(rawItems[i]);
              if (!item.id) { continue; }
              if (!item.senderId) { item.senderId = str(s.id); }
              if (!item.timestamp) { item.timestamp = latest; }
              if (item.timestamp > latest) { latest = item.timestamp; }
              if (!item.viewed) { unviewed++; }
              items.push(item);
            }
            items.sort(function (a, b) { return a.timestamp - b.timestamp; });
            var name = contactNameOf(contact);
            if (!name) { name = str(s && (s.name || s.pushname || s.id && s.id.user)); }
            var phone = '';
            try { phone = str(contact && contact.phoneNumber); } catch (e) {}
            var about = '';
            try {
              about = str(contact && contact.textStatusString) ||
                (contact && typeof contact.status === 'string' ? contact.status : '');
            } catch (e) {}
            var avatarUrl = '';
            try {
              if (cols && cols.ProfilePicThumb && typeof cols.ProfilePicThumb.get === 'function') {
                avatarUrl = thumbUrl(cols.ProfilePicThumb.get(str(s.id)));
                if (!avatarUrl && contact && contact.phoneNumber) {
                  avatarUrl = thumbUrl(cols.ProfilePicThumb.get(str(contact.phoneNumber)));
                }
              }
            } catch (e) {}
            if (!avatarUrl) {
              try {
                avatarUrl = avatarUrlOf({ id: str(s && s.id), contact: contact }, contact, cols);
              } catch (e) {}
            }
            return {
              id: id,
              name: name,
              phoneNumber: phone,
              about: about,
              avatarUrl: avatarUrl,
              latestTimestamp: latest,
              unviewedCount: unviewed,
              items: items
            };
          }

          function meStatusEntry(cols) {
            try {
              var meMod = window.require('WAWebUserPrefsMeUser');
              var pn = '';
              var lid = '';
              if (meMod) {
                if (typeof meMod.getMaybeMePnUser === 'function') {
                  pn = str(meMod.getMaybeMePnUser());
                }
                if (typeof meMod.getMaybeMeLidUser === 'function') {
                  lid = str(meMod.getMaybeMeLidUser());
                }
              }
              if (!pn && !lid) { return null; }
              var contact = null;
              try {
                contact = (cols.Contact &&
                  (cols.Contact.get(pn) || cols.Contact.get(lid))) || null;
              } catch (e) {}
              var ownStatus = null;
              try {
                ownStatus = (cols.Status &&
                  (cols.Status.get(lid) || cols.Status.get(pn))) || null;
              } catch (e) {}
              var entry = statusEntryOf(ownStatus || { id: pn || lid }, cols, '__me__', contact);
              if (contact) {
                entry.name = contactNameOf(contact) || entry.name;
                entry.about = str(contact.textStatusString) || entry.about;
                entry.phoneNumber = str(contact.phoneNumber) ||
                  (pn ? pn.replace('@c.us', '') : '');
              }
              if (!entry.name) { entry.name = 'My status'; }
              if (pn || lid) {
                try {
                  entry.avatarUrl = entry.avatarUrl ||
                    avatarUrlOf({ id: pn || lid }, contact, cols);
                } catch (e) {}
              }
              return entry;
            } catch (e) { return null; }
          }

          var lastStatusesJson = null;
          function statusesSnapshot(cols) {
            try {
              var out = [];
              var me = meStatusEntry(cols);
              var arr = [];
              try {
                arr = cols.Status ? cols.Status.getModelsArray() || [] : [];
              } catch (e) {}
              for (var i = 0; i < arr.length; i++) {
                var s = arr[i];
                if (!s || !s.id) { continue; }
                out.push(statusEntryOf(s, cols, '', null));
              }
              out.sort(function (a, b) { return b.latestTimestamp - a.latestTimestamp; });
              var payload = { type: 'statuses', me: me, data: out };
              var json = JSON.stringify(payload);
              if (json === lastStatusesJson) { return; }
              lastStatusesJson = json;
              post(payload);
            } catch (e) {
              post({ type: 'error', error: 'statuses: ' + (e && e.message ? e.message : e) });
            }
          }

          function postProfileUpdate(field, ok, error, requestId) {
            post({
              type: 'profile-update-result',
              field: field,
              ok: !!ok,
              error: error || '',
              requestId: requestId || ''
            });
          }

          function meAccounts(cols) {
            var out = { pn: '', lid: '', contact: null };
            try {
              var meMod = window.require('WAWebUserPrefsMeUser');
              if (meMod) {
                if (typeof meMod.getMaybeMePnUser === 'function') {
                  out.pn = str(meMod.getMaybeMePnUser());
                }
                if (typeof meMod.getMaybeMeLidUser === 'function') {
                  out.lid = str(meMod.getMaybeMeLidUser());
                }
              }
            } catch (e) {}
            try {
              if (cols && cols.Contact && typeof cols.Contact.get === 'function') {
                if (out.pn) { out.contact = cols.Contact.get(out.pn); }
                if (!out.contact && out.lid) { out.contact = cols.Contact.get(out.lid); }
              }
            } catch (e) {}
            return out;
          }

          function myProfilePicThumb(cols, me) {
            try {
              if (cols && cols.ProfilePicThumb && typeof cols.ProfilePicThumb.get === 'function') {
                if (me.pn) {
                  var pnThumb = cols.ProfilePicThumb.get(me.pn);
                  if (pnThumb) { return pnThumb; }
                }
                if (me.lid) {
                  var lidThumb = cols.ProfilePicThumb.get(me.lid);
                  if (lidThumb) { return lidThumb; }
                }
              }
            } catch (e) {}
            return null;
          }

          function profileSnapshot() {
            var cols = window.__WAVI_COLS__;
            if (!cols && window.require) {
              try { cols = window.require('WAWebCollections'); } catch (e) { cols = null; }
            }
            if (!cols) {
              post({ type: 'profile', data: { loaded: false } });
              return;
            }
            try {
              var me = meAccounts(cols);
              var contact = me.contact;
              var name = '';
              var about = '';
              var emoji = '';
              var dur = 86400;
              try {
                var conn = window.require('WAWebConnModel').Conn;
                name = str(conn && conn.pushname);
              } catch (e) {}
              if (contact) {
                if (!name) { name = contactNameOf(contact); }
                about = str(contact.textStatusString);
                emoji = str(contact.textStatusEmoji);
                var contactDur = Number(contact.textStatusEphemeralDuration);
                if (contactDur > 0) { dur = contactDur; }
              }
              if (!name) {
                try {
                  name = str(window.require('WAWebUserPrefsGeneral').getPushname());
                } catch (e) {}
              }
              var phone = '';
              try { phone = str(contact && contact.phoneNumber); } catch (e) {}
              if (!phone) { phone = phoneFromJid(me.pn || me.lid); }
              if (phone && phone.charAt(0) !== '+') {
                phone = '+' + phone.replace(/\D/g, '');
              }
              var thumb = myProfilePicThumb(cols, me);
              var avatarUrl = fullThumbUrl(thumb) || thumbUrl(thumb);
              post({
                type: 'profile',
                data: {
                  loaded: true,
                  name: name,
                  about: about,
                  aboutEmoji: emoji,
                  aboutDuration: dur,
                  phone: phone,
                  avatarUrl: avatarUrl
                }
              });
            } catch (e) {
              post({ type: 'profile', data: { loaded: false } });
            }
          }

          async function updateProfileName(name, requestId) {
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { throw new Error('store not ready'); }
              var value = String(name == null ? '' : name).trim();
              if (!value) { throw new Error('Name cannot be empty'); }
              var maxLen = 25;
              try {
                var constants = window.require('WAWebPushNameConstants');
                if (constants && constants.MAX_PUSHNAME_LENGTH) {
                  maxLen = Number(constants.MAX_PUSHNAME_LENGTH) || 25;
                }
              } catch (e) {}
              if (value.length > maxLen) {
                throw new Error('Name must be ' + maxLen + ' characters or fewer');
              }
              var syncMod = window.require('WAWebPushNameSync');
              var sync = syncMod && (syncMod.default || syncMod);
              if (!sync || typeof sync.getPushnameMutation !== 'function') {
                throw new Error('name update unavailable');
              }
              var mutation = sync.getPushnameMutation(Date.now(), value);
              var core = window.require('WAWebSyncdCoreApi');
              if (!core || typeof core.lockForSync !== 'function') {
                throw new Error('sync unavailable');
              }
              await core.lockForSync([], [mutation], function () {
                try {
                  var action = window.require('WAWebSetPushnameLocallyAction');
                  if (action && typeof action.setPushnameLocally === 'function') {
                    action.setPushnameLocally(value);
                  }
                } catch (e) {}
                return Promise.resolve();
              });
              postProfileUpdate('name', true, '', requestId);
              setTimeout(function () { try { profileSnapshot(); } catch (e) {} }, 350);
            } catch (e) {
              postProfileUpdate('name', false, sendErrorText(e), requestId);
            }
          }

          async function updateProfileAbout(text, emoji, requestId) {
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { throw new Error('store not ready'); }
              var value = String(text == null ? '' : text);
              var emojiValue = emoji ? String(emoji) : null;
              if (!value) { emojiValue = null; }
              var duration = 86400;
              try {
                duration = Number(
                  window.require('WAWebEphemeralAboutDurationsUtils')
                    .defaultTextStatusEphemeralDuration
                ) || 86400;
              } catch (e) {}
              var bridge = window.require('WAWebContactTextStatusBridge');
              if (!bridge || typeof bridge.setTextStatus !== 'function') {
                throw new Error('about update unavailable');
              }
              var result = await bridge.setTextStatus(value, emojiValue, duration);
              var status = result && result.result ? String(result.result) : '';
              if (status !== 'SUCCESS') {
                throw new Error(
                  'about update failed' + (status ? ': ' + status : '')
                );
              }
              try {
                var me = meAccounts(cols);
                var contact = me.contact || (
                  cols.Contact && typeof cols.Contact.getMeContact === 'function'
                    ? cols.Contact.getMeContact() : null
                );
                var update = window.require('WAWebUpdateTextStatusForContact');
                if (contact && update &&
                    typeof update.updateTextStatusForContact === 'function') {
                  update.updateTextStatusForContact({
                    contactId: contact.id,
                    textString: value,
                    emoji: emojiValue,
                    ephemeralDuration: duration,
                    newUpdateTime: window.require('WATimeUtils').unixTime(),
                    source: 'set-self'
                  });
                }
              } catch (e) {}
              postProfileUpdate('about', true, '', requestId);
              setTimeout(function () { try { profileSnapshot(); } catch (e) {} }, 350);
            } catch (e) {
              postProfileUpdate('about', false, sendErrorText(e), requestId);
            }
          }

          function squareJpeg(bitmap, size) {
            var canvas = document.createElement('canvas');
            canvas.width = size;
            canvas.height = size;
            var ctx = canvas.getContext('2d');
            var side = Math.min(bitmap.width, bitmap.height);
            var sx = Math.max(0, (bitmap.width - side) / 2);
            var sy = Math.max(0, (bitmap.height - side) / 2);
            ctx.drawImage(bitmap, sx, sy, side, side, 0, 0, size, size);
            return canvas.toDataURL('image/jpeg', 0.9);
          }

          async function setProfilePhoto(url, requestId) {
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { throw new Error('store not ready'); }
              var response = await fetch(url, { cache: 'no-store' });
              if (!response.ok) {
                throw new Error('photo read failed: HTTP ' + response.status);
              }
              var blob = await response.blob();
              var bitmap = null;
              try {
                bitmap = await createImageBitmap(blob);
              } catch (e) {
                throw new Error('photo decode failed');
              }
              if (!bitmap || !bitmap.width || !bitmap.height) {
                throw new Error('photo decode failed');
              }
              var full = squareJpeg(bitmap, 640);
              var thumb = squareJpeg(bitmap, 96);
              try { if (bitmap.close) { bitmap.close(); } } catch (e) {}
              var me = meAccounts(cols);
              var profilePicThumb = myProfilePicThumb(cols, me);
              if (!profilePicThumb) { throw new Error('profile picture unavailable'); }
              var action = null;
              try { action = window.require('WAWebProfilePicThumbAction'); } catch (e) {}
              if (action && typeof action.setProfilePic === 'function') {
                await action.setProfilePic({
                  full: full,
                  thumb: thumb,
                  profilePicThumb: profilePicThumb
                });
              } else {
                var bridge = window.require('WAWebContactProfilePicThumbBridge');
                if (!bridge || typeof bridge.sendSetPicture !== 'function') {
                  throw new Error('photo update unavailable');
                }
                var result = await bridge.sendSetPicture(
                  str(profilePicThumb.id), thumb, full
                );
                try {
                  if (result) {
                    profilePicThumb.set({ tag: result.tag, eurl: result.eurl });
                  }
                } catch (e) {}
              }
              postProfileUpdate('photo', true, '', requestId);
              setTimeout(function () { try { profileSnapshot(); } catch (e) {} }, 900);
            } catch (e) {
              postProfileUpdate('photo', false, sendErrorText(e), requestId);
            }
          }

          async function deleteProfilePhoto(requestId) {
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { throw new Error('store not ready'); }
              var me = meAccounts(cols);
              var profilePicThumb = myProfilePicThumb(cols, me);
              if (!profilePicThumb) { throw new Error('profile picture unavailable'); }
              var action = null;
              try { action = window.require('WAWebProfilePicThumbAction'); } catch (e) {}
              if (action && typeof action.deleteProfilePic === 'function') {
                await action.deleteProfilePic({ profilePicThumb: profilePicThumb });
              } else {
                var bridge = window.require('WAWebContactProfilePicThumbBridge');
                if (!bridge || typeof bridge.requestDeletePicture !== 'function') {
                  throw new Error('photo update unavailable');
                }
                await bridge.requestDeletePicture(str(profilePicThumb.id));
                try {
                  profilePicThumb.set({ tag: undefined, eurl: undefined });
                } catch (e) {}
              }
              postProfileUpdate('delete_photo', true, '', requestId);
              setTimeout(function () { try { profileSnapshot(); } catch (e) {} }, 700);
            } catch (e) {
              postProfileUpdate('delete_photo', false, sendErrorText(e), requestId);
            }
          }

          async function logout() {
            var posted = false;
            function finish(ok, error) {
              if (posted) { return; }
              posted = true;
              post({ type: 'logout-result', ok: ok, error: error || '' });
            }
            try {
              var socketMod = window.require('WAWebSocketModel');
              var socket = socketMod && socketMod.Socket;
              if (!socket || typeof socket.logout !== 'function') {
                throw new Error('logout API unavailable');
              }
              var reasons = window.require('WAWebLogoutReasonConstants');
              var reason = reasons && reasons.LogoutReason
                ? reasons.LogoutReason.UserInitiated : undefined;
              var trigger = reasons && reasons.LogoutTrigger
                ? reasons.LogoutTrigger.LogoutMenu : undefined;
              try {
                var busMod = window.require('WAWebBackendEventBus');
                var bus = busMod && busMod.BackendEventBus;
                if (bus && typeof bus.onLogout === 'function') {
                  bus.onLogout(function () { finish(true, ''); });
                }
              } catch (e) {}
              var result = socket.logout(reason, trigger);
              if (result && typeof result.then === 'function') {
                result.then(
                  function () { finish(true, ''); },
                  function (e) { finish(false, sendErrorText(e)); }
                );
              }
              // Socket.logout is fire-and-forget; wait for the backend logout event
              // or the unpair request timeout before clearing the WebView session.
              setTimeout(function () { finish(true, ''); }, 5000);
            } catch (e) {
              finish(false, sendErrorText(e));
            }
          }

          function safeNumber(value, fallback) {
            var n = Number(value);
            return isFinite(n) ? n : (fallback || 0);
          }

          function modelList(coll) {
            if (!coll) { return []; }
            try {
              if (typeof coll.getModelsArray === 'function') {
                return coll.getModelsArray() || [];
              }
              if (Object.prototype.toString.call(coll) === '[object Array]') {
                return coll;
              }
              if (typeof coll.length === 'number') {
                var out = [];
                for (var i = 0; i < coll.length; i++) { out.push(coll[i]); }
                return out;
              }
            } catch (e) {}
            return [];
          }

          function groupMetadataOf(chat) {
            if (!chat) { return null; }
            try { return chat.groupMetadata || chat.__x_groupMetadata || null; } catch (e) {}
            return null;
          }

          function detailKindOf(chat) {
            var id = str(chat && chat.id);
            if (id.slice(-11) === '@newsletter') { return 'channel'; }
            var gm = groupMetadataOf(chat);
            if (gm && (gm.__x_isParentGroup || gm.isParentGroup)) { return 'community'; }
            if (id.slice(-5) === '@g.us' || gm) { return 'group'; }
            return 'contact';
          }

          function normalizedPhone(value) {
            var raw = str(value);
            if (!raw) { return ''; }
            var fromJid = phoneFromJid(raw);
            if (fromJid) { return fromJid; }
            var digits = raw.replace(/\D/g, '');
            return digits ? ('+' + digits) : '';
          }

          function contactIsMine(contact) {
            if (!contact) { return false; }
            try {
              var getters = window.require('WAWebFrontendContactGetters');
              if (getters && typeof getters.getIsMyContact === 'function') {
                return !!getters.getIsMyContact(contact);
              }
            } catch (e) {}
            try {
              if (typeof contact.isMyContact === 'boolean') { return contact.isMyContact; }
              if (typeof contact.isContact === 'boolean') { return contact.isContact; }
            } catch (e) {}
            return !!(contact.name || contact.shortName || contact.username);
          }

          function contactSnapshot(cols, chat, contact) {
            var out = {
              name: '',
              phone: '',
              username: '',
              about: '',
              isBusiness: false,
              isEnterprise: false,
              isBlocked: false,
              isMyContact: false
            };
            if (contact) {
              out.name = contactNameOf(contact);
              out.phone = normalizedPhone(contact.phoneNumber);
              out.username = str(contact.username);
              out.about = str(contact.textStatusString) ||
                (typeof contact.status === 'string' ? contact.status : '');
              out.isBusiness = !!contact.isBusiness;
              out.isEnterprise = !!contact.isEnterprise;
              out.isBlocked = !!contact.isContactBlocked;
              out.isMyContact = contactIsMine(contact);
            }
            var chatId = str(chat && chat.id);
            if (!out.phone && chatId.slice(-5) === '@c.us') {
              out.phone = normalizedPhone(chatId);
            }
            if (!out.name) {
              out.name = str(chat && (chat.name || chat.formattedTitle)) ||
                out.username || out.phone || chatId;
            }
            if (!out.about) {
              out.about = str(chat && chat.about);
            }
            return out;
          }

          function jidMatches(a, b) {
            var left = str(a);
            var right = str(b);
            if (!left || !right) { return false; }
            return left === right;
          }

          function isMeParticipant(participant, contact, me) {
            var id = str(participant && participant.id);
            var contactId = str(contact && contact.id);
            var phone = str(contact && contact.phoneNumber);
            var mePhone = str(me.contact && me.contact.phoneNumber);
            if (jidMatches(id, me.pn) || jidMatches(id, me.lid)) { return true; }
            if (jidMatches(contactId, me.pn) || jidMatches(contactId, me.lid)) { return true; }
            if (mePhone && jidMatches(phone, mePhone)) { return true; }
            try {
              if (participant && typeof participant.isMe === 'boolean') {
                return participant.isMe;
              }
            } catch (e) {}
            return false;
          }

          function isActiveGroupMember(cols, chat, gm) {
            if (chat && chat.isReadOnly) { return false; }
            try {
              if (gm && typeof gm.iAmMember === 'function') {
                return !!gm.iAmMember();
              }
            } catch (e) {}
            var participants = modelList(gm && (gm.participants || gm.__x_participants));
            if (!participants.length) { return true; }
            var me = meAccounts(cols);
            for (var i = 0; i < participants.length; i++) {
              var p = participants[i];
              var contact = null;
              try { contact = p && p.contact; } catch (e) {}
              if (isMeParticipant(p, contact, me)) { return true; }
            }
            return false;
          }

          async function communitySubgroupsOf(cols, chat, gm) {
            var parentId = str(chat && chat.id);
            var metas = [];
            var out = [];
            var seen = {};
            function addSubgroup(meta, sourceChat) {
              var id = str(meta && meta.id) || str(sourceChat && sourceChat.id);
              if (!id || id === parentId || seen[id]) { return; }
              seen[id] = true;
              var subChat = sourceChat || findChat(cols, id);
              var subMeta = meta || groupMetadataOf(subChat) || {};
              var participants = modelList(
                (subMeta && (subMeta.participants || subMeta.__x_participants)) ||
                (subChat && subChat.groupMetadata &&
                  subChat.groupMetadata.participants)
              );
              var size = safeNumber(
                (subMeta && (subMeta.size || subMeta.__x_size)) ||
                (subChat && subChat.groupMetadata && subChat.groupMetadata.size),
                0
              );
              var count = Math.max(0, size);
              if (participants.length > count) { count = participants.length; }
              var name = str(subMeta && (subMeta.subject || subMeta.name)) ||
                str(subChat && (subChat.name || subChat.formattedTitle)) ||
                id;
              var avatar = '';
              try {
                avatar = avatarUrlOf(
                  subChat || { id: id },
                  contactOf(cols, subChat || { id: id }),
                  cols
                );
              } catch (e) {}
              out.push({
                id: id,
                name: name,
                memberCount: count,
                avatarUrl: avatar
              });
            }
            try {
              var dbCommunity = window.require('WAWebDBCommunity');
              if (dbCommunity &&
                  typeof dbCommunity.getJoinedSubgroupsMetadata === 'function') {
                var fetched = await dbCommunity.getJoinedSubgroupsMetadata(parentId);
                metas = modelList(fetched);
              }
            } catch (e) { metas = []; }
            for (var i = 0; i < metas.length; i++) {
              var meta = metas[i];
              addSubgroup(meta, findChat(cols, str(meta && meta.id)));
            }
            var joinedIds = modelList(
              gm && (gm.joinedSubgroups || gm.__x_joinedSubgroups)
            );
            for (var j = 0; j < joinedIds.length; j++) {
              var item = joinedIds[j];
              var joinedId = typeof item === 'string'
                ? item
                : str(item && (item.id || item.__x_id));
              if (joinedId && !seen[joinedId]) {
                addSubgroup(null, findChat(cols, joinedId));
              }
            }
            try {
              var allChats = cols.Chat && cols.Chat.getModelsArray
                ? (cols.Chat.getModelsArray() || []) : [];
              for (var k = 0; k < allChats.length; k++) {
                var candidate = allChats[k];
                var candidateMeta = groupMetadataOf(candidate);
                var parent = candidateMeta && (
                  str(candidateMeta.parentGroup || candidateMeta.__x_parentGroup)
                );
                if (parent === parentId) { addSubgroup(null, candidate); }
              }
            } catch (e) {}
            out.sort(function (a, b) {
              return (b.memberCount || 0) - (a.memberCount || 0);
            });
            return out;
          }

          async function chatDetail(chatId, requestId) {
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { throw new Error('store not ready'); }
              var chat = findChat(cols, chatId);
              if (!chat) { throw new Error('chat not found'); }
              var kind = detailKindOf(chat);
              var contact = contactOf(cols, chat);
              var contactInfo = contactSnapshot(cols, chat, contact);
              var name = contactInfo.name;
              var chatName = str(chat.name || chat.formattedTitle);
              if (chatName && !/^[+\d\s()-]+$/.test(chatName)) {
                name = chatName;
              }
              var detail = {
                chatId: str(chat.id),
                kind: kind,
                name: name || str(chat.id),
                avatarUrl: avatarUrlOf(chat, contact, cols),
                avatarFullUrl: avatarFullUrlOf(chat, contact, cols),
                phone: '',
                username: '',
                about: '',
                isBusiness: false,
                isEnterprise: false,
                isBlocked: false,
                isMyContact: false,
                description: '',
                owner: '',
                createdAt: 0,
                memberCount: 0,
                adminCount: 0,
                participants: [],
                isAdmin: false,
                isSuperAdmin: false,
                isMember: true,
                isReadOnly: false,
                isAnnounce: false,
                isRestrict: false,
                ephemeralSeconds: 0,
                membershipApproval: false,
                parentCommunityId: '',
                parentCommunityName: '',
                isParentGroup: false,
                subgroups: [],
                subgroupCount: 0,
                isTerminated: false,
                isSuspended: false,
                followers: 0,
                isVerified: false
              };
              if (kind === 'contact') {
                detail.name = contactInfo.name || name || str(chat.id);
                detail.phone = contactInfo.phone;
                detail.username = contactInfo.username;
                detail.about = contactInfo.about;
                detail.isBusiness = contactInfo.isBusiness;
                detail.isEnterprise = contactInfo.isEnterprise;
                detail.isBlocked = contactInfo.isBlocked;
                detail.isMyContact = contactInfo.isMyContact;
              } else if (kind === 'channel') {
                var meta = null;
                try {
                  meta = chat.__x_newsletterMetadata || chat.newsletterMetadata || null;
                } catch (e) { meta = null; }
                if (meta) {
                  name = str(meta.__x_name || meta.name) || name;
                  detail.description = str(
                    meta.__x_description || meta.description
                  );
                  detail.followers = Math.max(0, safeNumber(
                    meta.__x_subscriberCount || meta.subscriberCount ||
                    meta.__x_followersCount || meta.followersCount ||
                    meta.__x_memberCount || meta.memberCount, 0
                  ));
                  detail.isVerified = !!(meta.__x_verified || meta.verified);
                  detail.createdAt = Math.max(0, safeNumber(
                    meta.__x_creationTime || meta.creationTime ||
                    meta.__x_creation || meta.creation, 0
                  ));
                }
                if (!detail.description) {
                  detail.description = str(chat.about || '');
                }
                detail.name = name || str(chat.id);
                detail.followers = Math.max(detail.followers, safeNumber(
                  chat.__x_subscriberCount || chat.subscriberCount ||
                  chat.__x_followersCount || chat.followersCount, 0
                ));
                detail.isVerified = detail.isVerified ||
                  !!(chat.__x_verified || chat.verified);
              } else {
                var gm = groupMetadataOf(chat) || {};
                var me = meAccounts(cols);
                var participantsRaw = modelList(
                  gm.participants || gm.__x_participants
                );
                var participants = [];
                var adminCount = 0;
                var meFound = false;
                for (var i = 0; i < participantsRaw.length; i++) {
                  var p = participantsRaw[i];
                  if (!p) { continue; }
                  var pContact = null;
                  try { pContact = p.contact; } catch (e) {}
                  if (!pContact) {
                    try {
                      if (cols.Contact && typeof cols.Contact.get === 'function') {
                        pContact = cols.Contact.get(str(p.id));
                      }
                    } catch (e) {}
                  }
                  var pInfo = contactSnapshot(
                    cols,
                    { id: str(p.id) },
                    pContact
                  );
                  var isAdmin = !!p.isAdmin;
                  var isSuperAdmin = !!p.isSuperAdmin;
                  var isMe = isMeParticipant(p, pContact, me);
                  if (isAdmin || isSuperAdmin) { adminCount++; }
                  if (isMe) { meFound = true; }
                  if (participants.length < 200) {
                    participants.push({
                      id: str(p.id),
                      name: pInfo.name || str(p.id),
                      phone: pInfo.phone,
                      isAdmin: isAdmin,
                      isSuperAdmin: isSuperAdmin,
                      isMe: isMe
                    });
                  }
                }
                participants.sort(function (a, b) {
                  var left = (a.isSuperAdmin ? 2 : 0) + (a.isAdmin ? 1 : 0);
                  var right = (b.isSuperAdmin ? 2 : 0) + (b.isAdmin ? 1 : 0);
                  if (left !== right) { return right - left; }
                  if (a.isMe !== b.isMe) { return a.isMe ? -1 : 1; }
                  return (a.name || '').localeCompare(b.name || '');
                });
                var isAdmin = false;
                var isSuperAdmin = false;
                var isMember = true;
                try {
                  if (typeof gm.iAmAdmin === 'function') {
                    isAdmin = !!gm.iAmAdmin();
                  }
                  if (typeof gm.iAmSuperAdmin === 'function') {
                    isSuperAdmin = !!gm.iAmSuperAdmin();
                  }
                  if (typeof gm.iAmMember === 'function') {
                    isMember = !!gm.iAmMember();
                  } else if (participantsRaw.length) {
                    isMember = meFound;
                  }
                } catch (e) {
                  isMember = meFound || !chat.isReadOnly;
                }
                if (!isAdmin && !isSuperAdmin) {
                  for (var a = 0; a < participants.length; a++) {
                    if (participants[a].isMe) {
                      isAdmin = participants[a].isAdmin;
                      isSuperAdmin = participants[a].isSuperAdmin;
                      break;
                    }
                  }
                }
                var ownerId = str(gm.owner || gm.__x_owner);
                var ownerName = ownerId ? contactNameFromJid(cols, ownerId) : '';
                var parentId = str(gm.parentGroup || gm.__x_parentGroup);
                var parentName = '';
                if (parentId) {
                  var parentChat = findChat(cols, parentId);
                  parentName = parentChat
                    ? str(parentChat.name || parentChat.formattedTitle)
                    : contactNameFromJid(cols, parentId);
                }
                var isParent = !!(gm.__x_isParentGroup || gm.isParentGroup);
                var subgroups = [];
                if (isParent) {
                  try {
                    subgroups = await communitySubgroupsOf(cols, chat, gm);
                  } catch (e) { subgroups = []; }
                }
                var memberCount = Math.max(
                  0,
                  safeNumber(gm.size || gm.__x_size, 0)
                );
                if (participantsRaw.length > memberCount) {
                  memberCount = participantsRaw.length;
                }
                var joinedIds = modelList(
                  gm.joinedSubgroups || gm.__x_joinedSubgroups
                );
                var subgroupCount = subgroups.length;
                if (!subgroupCount) { subgroupCount = joinedIds.length; }
                if (!subgroupCount) {
                  var declared = safeNumber(gm.numSubgroups || gm.__x_numSubgroups, 0);
                  if (declared > 0) { subgroupCount = declared; }
                }
                detail.name = str(gm.subject || gm.__x_subject) || name ||
                  str(chat.id);
                detail.description = str(gm.desc || gm.__x_desc);
                if (!detail.description) { detail.description = str(chat.about || ''); }
                detail.owner = ownerName || ownerId;
                detail.createdAt = Math.max(0, safeNumber(
                  gm.creation || gm.__x_creation, 0
                ));
                detail.memberCount = memberCount;
                detail.adminCount = adminCount;
                detail.participants = participants;
                detail.isAdmin = isAdmin;
                detail.isSuperAdmin = isSuperAdmin;
                detail.isMember = isMember;
                detail.isReadOnly = !!chat.isReadOnly || !isMember;
                detail.isAnnounce = !!(gm.announce || gm.__x_announce);
                detail.isRestrict = !!(gm.restrict || gm.__x_restrict);
                detail.ephemeralSeconds = Math.max(0, safeNumber(
                  gm.ephemeralDuration || gm.__x_ephemeralDuration, 0
                ));
                detail.membershipApproval = !!(
                  gm.membershipApprovalMode || gm.__x_membershipApprovalMode
                );
                detail.parentCommunityId = parentId;
                detail.parentCommunityName = parentName;
                detail.isParentGroup = isParent;
                detail.subgroups = subgroups;
                detail.subgroupCount = subgroupCount;
                detail.isTerminated = !!(gm.terminated || gm.__x_terminated);
                detail.isSuspended = !!(gm.suspended || gm.__x_suspended);
              }
              post({
                type: 'chat-detail',
                chatId: str(chatId),
                requestId: requestId || '',
                ok: true,
                error: '',
                data: detail
              });
            } catch (e) {
              post({
                type: 'chat-detail',
                chatId: str(chatId),
                requestId: requestId || '',
                ok: false,
                error: sendErrorText(e)
              });
            }
          }

          function unproxyChat(chat) {
            try {
              var stateUtils = window.require('WAWebStateUtils');
              if (stateUtils && typeof stateUtils.unproxy === 'function') {
                return stateUtils.unproxy(chat);
              }
            } catch (e) {}
            return chat;
          }

          async function sendDeleteChat(chat) {
            var mod = window.require('WAWebDeleteChatAction');
            if (!mod) { throw new Error('delete chat API unavailable'); }
            var target = unproxyChat(chat);
            if (typeof mod.sendDeleteWithStatus === 'function') {
              var result = await mod.sendDeleteWithStatus(target, false);
              if (result === false) { return false; }
              if (result && typeof result.status === 'number') {
                return result.status === 200;
              }
              return true;
            }
            if (typeof mod.sendDelete === 'function') {
              await mod.sendDelete(target, false);
              return true;
            }
            throw new Error('delete chat API unavailable');
          }

          async function exitGroupWithApi(chat) {
            var mod = window.require('WAWebExitGroupAction');
            if (!mod || typeof mod.sendExitGroup !== 'function') {
              throw new Error('exit group API unavailable');
            }
            var result = await mod.sendExitGroup(unproxyChat(chat));
            return result !== false;
          }

          async function leaveCommunityJob(chatId) {
            var job = window.require('WAWebGroupExitJob');
            if (!job || typeof job.leaveCommunity !== 'function') {
              throw new Error('exit community API unavailable');
            }
            var result = await job.leaveCommunity(chatId);
            var code = result && typeof result.code !== 'undefined'
              ? Number(result.code) : NaN;
            if (code === 200) { return true; }
            throw new Error(
              'community leave failed' +
              (isFinite(code) ? ' (code ' + code + ')' : '')
            );
          }

          async function deleteGroupAction(cols, chat) {
            var gm = groupMetadataOf(chat);
            var active = isActiveGroupMember(cols, chat, gm);
            if (active) {
              var exited = await exitGroupWithApi(chat);
              if (!exited && !chat.isReadOnly) {
                throw new Error('could not exit group');
              }
            }
            var deleted = await sendDeleteChat(chat);
            if (!deleted) { throw new Error('could not delete group'); }
            return [str(chat.id)];
          }

          async function exitGroupAction(cols, chat) {
            var gm = groupMetadataOf(chat);
            if (!isActiveGroupMember(cols, chat, gm)) {
              throw new Error('already left group');
            }
            var exited = await exitGroupWithApi(chat);
            if (!exited) { throw new Error('could not exit group'); }
            return [];
          }

          async function exitCommunityAction(cols, chat, gm) {
            var chatId = str(chat.id);
            await leaveCommunityJob(chatId);
            try {
              if (gm && typeof gm.trigger === 'function') {
                gm.trigger('exitParentGroup');
              }
            } catch (e) {}
            return [];
          }

          async function deleteCommunityAction(cols, chat, gm) {
            var chatId = str(chat.id);
            var subgroupChats = [];
            var removedIds = [];
            try {
              var subgroups = await communitySubgroupsOf(cols, chat, gm);
              for (var i = 0; i < subgroups.length; i++) {
                var subChat = findChat(cols, subgroups[i].id);
                if (subChat) { subgroupChats.push(subChat); }
              }
            } catch (e) { subgroupChats = []; }
            await leaveCommunityJob(chatId);
            try {
              if (gm && typeof gm.trigger === 'function') {
                gm.trigger('exitParentGroup');
              }
            } catch (e) {}
            for (var j = 0; j < subgroupChats.length; j++) {
              var sub = subgroupChats[j];
              var subId = str(sub.id);
              try {
                if (await sendDeleteChat(sub)) { removedIds.push(subId); }
              } catch (e) {}
            }
            var parentDeleted = await sendDeleteChat(chat);
            if (!parentDeleted) { throw new Error('could not delete community'); }
            removedIds.push(chatId);
            return removedIds;
          }

          async function deleteContactAction(cols, chat) {
            var contact = contactOf(cols, chat);
            if (!contact) { throw new Error('contact not found'); }
            var mod = window.require('WAWebDeleteContactAction');
            if (!mod || typeof mod.deleteContactAction !== 'function') {
              throw new Error('delete contact API unavailable');
            }
            var contactId = str(contact.id) || str(chat.id);
            var phone = str(contact.phoneNumber);
            var username = str(contact.username);
            var lid = contactId.slice(-4) === '@lid'
              ? contactId : str(contact.lid);
            var payload = null;
            if (username && lid.slice(-4) === '@lid') {
              payload = { username: username, lid: lid };
            } else if (phone) {
              payload = { phoneNumber: phone };
            } else {
              payload = { phoneNumber: contactId };
            }
            var result = await mod.deleteContactAction(payload);
            if (result === false) { throw new Error('could not delete contact'); }
            if (result && typeof result === 'object') {
              if (result.ok === false) {
                throw new Error(sendErrorText(result.error || 'could not delete contact'));
              }
              if (typeof result.status === 'number' && result.status >= 400) {
                throw new Error('could not delete contact');
              }
            }
            return [];
          }

          function requireMod(name) {
            try { return window.require ? window.require(name) : null; } catch (e) {
              return null;
            }
          }

          function actionErrorText(e) {
            if (!e) { return 'unknown error'; }
            var msg = '';
            try { if (e.message) { msg = String(e.message); } } catch (err) {}
            if (!msg) {
              try { if (e.text) { msg = String(e.text); } } catch (err) {}
            }
            if (!msg || msg === '[object Object]') {
              try { msg = String(e); } catch (err) { msg = ''; }
            }
            if (!msg || msg === '[object Object]') {
              try { if (e.name) { msg = String(e.name); } } catch (err) {}
            }
            if (!msg || msg === '[object Object]') { msg = 'action failed'; }
            if (msg === 'ActionError') { msg = 'action failed'; }
            return msg;
          }

          function parseMemberIdsCsv(value) {
            var out = [];
            var parts = String(value == null ? '' : value).split(/[\n,;]+/);
            for (var i = 0; i < parts.length; i++) {
              var id = parts[i].trim();
              if (id && out.indexOf(id) < 0) { out.push(id); }
            }
            return out;
          }

          function userWidFactory(jid) {
            var value = str(jid);
            if (!value) { return null; }
            var factory = requireMod('WAWebWidFactory');
            if (factory) {
              try {
                if (typeof factory.createUserWidOrThrow === 'function') {
                  return factory.createUserWidOrThrow(value);
                }
              } catch (e) {}
              try {
                if (typeof factory.asUserWidOrThrow === 'function') {
                  return factory.asUserWidOrThrow(value);
                }
              } catch (e) {}
              try {
                if (typeof factory.createWid === 'function') {
                  return factory.createWid(value);
                }
              } catch (e) {}
            }
            try {
              var widMod = requireMod('WAWebWid');
              if (widMod) {
                if (typeof widMod.createWid === 'function') {
                  return widMod.createWid(value);
                }
                if (typeof widMod === 'function') { return widMod(value); }
              }
            } catch (e) {}
            return null;
          }

          function normalizeMemberJid(value) {
            var jid = str(value).trim();
            if (!jid) { return ''; }
            if (jid.indexOf('@') < 0) {
              var digits = jid.replace(/\D/g, '');
              if (!digits) { return ''; }
              jid = digits + '@c.us';
            }
            if (jid.slice(-5) === '@g.us' || jid.slice(-11) === '@newsletter') {
              return '';
            }
            return jid;
          }

          function contactForMember(cols, rawId) {
            var jid = normalizeMemberJid(rawId);
            if (!jid) { return null; }
            var contact = null;
            try {
              if (cols.Contact && typeof cols.Contact.get === 'function') {
                contact = cols.Contact.get(jid);
              }
            } catch (e) { contact = null; }
            if (contact) { return contact; }
            var wid = userWidFactory(jid);
            if (!wid) { return null; }
            if (jid.slice(-4) === '@lid') {
              return {
                id: wid, lid: wid, phoneNumber: null,
                name: '', pushname: '', shortName: '', username: ''
              };
            }
            return {
              id: wid, lid: null, phoneNumber: wid,
              name: '', pushname: '', shortName: '', username: ''
            };
          }

          function groupParticipantById(gm, id) {
            var target = str(id);
            if (!target) { return null; }
            var participants = modelList(gm && (gm.participants || gm.__x_participants));
            for (var i = 0; i < participants.length; i++) {
              var p = participants[i];
              if (!p) { continue; }
              if (str(p.id) === target) { return p; }
              try {
                if (p.phoneNumber && str(p.phoneNumber) === target) { return p; }
              } catch (e) {}
              try {
                if (p.userWid && str(p.userWid) === target) { return p; }
              } catch (e) {}
            }
            try {
              if (gm && gm.participants && typeof gm.participants.get === 'function') {
                var direct = gm.participants.get(target);
                if (direct) { return direct; }
              }
            } catch (e) {}
            return null;
          }

          function resolveGroupParticipants(gm, ids) {
            var out = [];
            for (var i = 0; i < ids.length; i++) {
              var p = groupParticipantById(gm, ids[i]);
              if (!p) { throw new Error('member not found'); }
              if (out.indexOf(p) < 0) { out.push(p); }
            }
            if (!out.length) { throw new Error('member required'); }
            return out;
          }

          function requireGroupChat(cols, chatId) {
            var chat = findChat(cols, chatId);
            if (!chat) { throw new Error('chat not found'); }
            var id = str(chat.id);
            if (id.slice(-5) !== '@g.us' && !groupMetadataOf(chat)) {
              throw new Error('not a group');
            }
            return chat;
          }

          function refreshGroupViews(cols, chatId) {
            setTimeout(function () {
              try { chatsSnapshot(cols); } catch (e) {}
              try { chatListsSnapshot(cols); } catch (e) {}
              try {
                if (chatId) { chatDetail(chatId, ''); }
              } catch (e) {}
            }, 900);
          }

          async function addGroupMembersAction(cols, chat, ids) {
            var mod = requireMod('WAWebModifyParticipantsGroupAction');
            if (!mod || typeof mod.addParticipants !== 'function') {
              throw new Error('add member API unavailable');
            }
            var contacts = [];
            var seen = {};
            for (var i = 0; i < ids.length; i++) {
              var jid = normalizeMemberJid(ids[i]);
              if (!jid || seen[jid]) { continue; }
              seen[jid] = true;
              var contact = contactForMember(cols, jid);
              if (contact) { contacts.push(contact); }
            }
            if (!contacts.length) { throw new Error('Select at least one member'); }
            await mod.addParticipants(chat, contacts, [], 'chat_add');
          }

          async function removeGroupMembersAction(cols, chat, ids) {
            var gm = groupMetadataOf(chat);
            var participants = resolveGroupParticipants(gm, ids);
            var mod = requireMod('WAWebModifyParticipantsGroupAction');
            if (!mod || typeof mod.removeParticipants !== 'function') {
              throw new Error('remove member API unavailable');
            }
            var result = await mod.removeParticipants(chat, participants);
            if (result === false) { throw new Error('could not remove member'); }
          }

          async function promoteGroupMembersAction(cols, chat, ids) {
            var gm = groupMetadataOf(chat);
            var participants = resolveGroupParticipants(gm, ids);
            var mod = requireMod('WAWebModifyParticipantsGroupAction');
            if (!mod || typeof mod.promoteParticipants !== 'function') {
              throw new Error('promote member API unavailable');
            }
            var result = await mod.promoteParticipants(chat, participants);
            if (result === false) { throw new Error('could not make admin'); }
          }

          async function demoteGroupMembersAction(cols, chat, ids) {
            var gm = groupMetadataOf(chat);
            var participants = resolveGroupParticipants(gm, ids);
            var mod = requireMod('WAWebModifyParticipantsGroupAction');
            if (!mod || typeof mod.demoteParticipants !== 'function') {
              throw new Error('demote member API unavailable');
            }
            var result = await mod.demoteParticipants(chat, participants);
            if (result === false) { throw new Error('could not dismiss admin'); }
          }

          async function setGroupSubjectAction(cols, chat, subjectText) {
            var value = String(subjectText == null ? '' : subjectText).trim();
            if (!value) { throw new Error('Group name cannot be empty'); }
            var gm = groupMetadataOf(chat);
            var current = str(gm && (gm.subject || gm.__x_subject)) || str(chat.name);
            if (current && value === current) {
              throw new Error('Group name is unchanged');
            }
            var mod = requireMod('WAWebSetSubjectGroupAction');
            if (mod && typeof mod.setGroupSubject === 'function') {
              var result = await mod.setGroupSubject(chat, value);
              if (result === false) { throw new Error('Could not rename group'); }
              return;
            }
            var job = requireMod('WAWebGroupModifyInfoJob');
            if (!job || typeof job.setGroupSubject !== 'function') {
              throw new Error('group rename unavailable');
            }
            await job.setGroupSubject(unproxyChat(chat).id, value);
          }

          async function setGroupDescriptionAction(cols, chat, descriptionText) {
            var value = String(descriptionText == null ? '' : descriptionText).trim();
            var gm = groupMetadataOf(chat) || {};
            var current = str(gm.desc || gm.__x_desc).trim();
            if (value === current) {
              throw new Error(value
                ? 'Group description is unchanged'
                : 'Group description is already empty');
            }
            var mod = requireMod('WAWebSetDescAction');
            var fn = null;
            if (mod) {
              var names = [
                'setGroupDescription', 'setDesc', 'setGroupDesc', 'default'
              ];
              for (var i = 0; i < names.length; i++) {
                if (typeof mod[names[i]] === 'function') {
                  fn = mod[names[i]];
                  break;
                }
              }
              if (!fn && typeof mod === 'function') { fn = mod; }
              if (!fn) {
                try {
                  for (var key in mod) {
                    if (typeof mod[key] === 'function' && /desc/i.test(key)) {
                      fn = mod[key];
                      break;
                    }
                  }
                } catch (e) {}
              }
            }
            if (fn) {
              var result = await fn(chat, value);
              if (result === false) {
                throw new Error('could not update description');
              }
              return;
            }
            var job = requireMod('WAWebGroupModifyInfoJob');
            if (!job || typeof job.setGroupDescription !== 'function') {
              throw new Error('group description unavailable');
            }
            var newDescId = '';
            try {
              var rnd = requireMod('WARandomHex');
              if (rnd && typeof rnd.randomHex === 'function') {
                newDescId = str(rnd.randomHex(8));
              }
            } catch (e) {}
            if (!newDescId) {
              newDescId = Math.random().toString(16).slice(2, 10);
            }
            await job.setGroupDescription({
              desc: value === '' ? null : value,
              groupWid: unproxyChat(chat).id,
              newDescId: newDescId,
              prevDescId: gm.descId || gm.__x_descId
            });
          }

          function groupProfilePicThumb(cols, chat) {
            var chatId = str(chat.id);
            var thumb = null;
            try {
              if (cols.ProfilePicThumb && typeof cols.ProfilePicThumb.get === 'function') {
                thumb = cols.ProfilePicThumb.get(chatId);
              }
            } catch (e) { thumb = null; }
            if (thumb) { return thumb; }
            try {
              if (cols.ProfilePicThumb && typeof cols.ProfilePicThumb.gadd === 'function') {
                return cols.ProfilePicThumb.gadd({ id: chatId });
              }
            } catch (e) {}
            return null;
          }

          async function photoJpegsFromUrl(url) {
            var response = await fetch(url, { cache: 'no-store' });
            if (!response.ok) {
              throw new Error('photo read failed: HTTP ' + response.status);
            }
            var blob = await response.blob();
            var bitmap = null;
            try {
              bitmap = await createImageBitmap(blob);
            } catch (e) {
              throw new Error('photo decode failed');
            }
            if (!bitmap || !bitmap.width || !bitmap.height) {
              throw new Error('photo decode failed');
            }
            var full = squareJpeg(bitmap, 640);
            var thumb = squareJpeg(bitmap, 96);
            try { if (bitmap.close) { bitmap.close(); } } catch (e) {}
            return { full: full, thumb: thumb };
          }

          async function setGroupPhotoAction(cols, chat, url, requestId) {
            try {
              var profilePicThumb = groupProfilePicThumb(cols, chat);
              if (!profilePicThumb) { throw new Error('group picture unavailable'); }
              var jpegs = await photoJpegsFromUrl(url);
              var action = requireMod('WAWebProfilePicThumbAction');
              if (action && typeof action.setProfilePic === 'function') {
                await action.setProfilePic({
                  full: jpegs.full,
                  thumb: jpegs.thumb,
                  profilePicThumb: profilePicThumb
                });
              } else {
                var bridge = requireMod('WAWebContactProfilePicThumbBridge');
                if (!bridge || typeof bridge.sendSetPicture !== 'function') {
                  throw new Error('photo update unavailable');
                }
                var result = await bridge.sendSetPicture(
                  str(profilePicThumb.id) || str(chat.id),
                  jpegs.thumb,
                  jpegs.full
                );
                try {
                  if (result) {
                    profilePicThumb.set({ tag: result.tag, eurl: result.eurl });
                  }
                } catch (e) {}
              }
              post({
                type: 'chat-action-result',
                chatId: str(chat.id),
                action: 'set_group_photo',
                ok: true,
                error: '',
                requestId: requestId || '',
                removedChatIds: [],
                resultChatId: '',
                resultName: ''
              });
              refreshGroupViews(cols, str(chat.id));
            } catch (e) {
              post({
                type: 'chat-action-result',
                chatId: str(chat && chat.id),
                action: 'set_group_photo',
                ok: false,
                error: actionErrorText(e),
                requestId: requestId || '',
                removedChatIds: [],
                resultChatId: '',
                resultName: ''
              });
            }
          }

          async function deleteGroupPhotoAction(cols, chat) {
            var profilePicThumb = groupProfilePicThumb(cols, chat);
            if (!profilePicThumb) { throw new Error('group picture unavailable'); }
            var action = requireMod('WAWebProfilePicThumbAction');
            if (action && typeof action.deleteProfilePic === 'function') {
              await action.deleteProfilePic({ profilePicThumb: profilePicThumb });
              return;
            }
            var bridge = requireMod('WAWebContactProfilePicThumbBridge');
            if (!bridge || typeof bridge.requestDeletePicture !== 'function') {
              throw new Error('photo update unavailable');
            }
            await bridge.requestDeletePicture(
              str(profilePicThumb.id) || str(chat.id)
            );
          }

          function findChatByPhone(cols, digits, widStr) {
            if (widStr) {
              var direct = findChat(cols, widStr);
              if (direct) { return direct; }
            }
            if (digits) {
              var phoneChat = findChat(cols, digits + '@c.us');
              if (phoneChat) { return phoneChat; }
            }
            try {
              var arr = cols.Chat.getModelsArray() || [];
              for (var i = 0; i < arr.length; i++) {
                var ch = arr[i];
                var id = str(ch && ch.id);
                if (!id || id.slice(-11) === '@newsletter') { continue; }
                if (widStr && id === widStr) { return ch; }
                if (digits && id.slice(-5) === '@c.us' &&
                    id.split('@')[0].replace(/\D/g, '') === digits) {
                  return ch;
                }
                var contact = contactOf(cols, ch);
                var phone = normalizedPhone(contact && contact.phoneNumber);
                if (digits && phone &&
                    phone.replace(/\D/g, '') === digits) {
                  return ch;
                }
              }
            } catch (e) {}
            return null;
          }

          async function ensureChatForWid(cols, widStr, name) {
            var target = str(widStr);
            if (!target) { return null; }
            var existing = findChat(cols, target);
            if (existing) { return existing; }
            var widObj = userWidFactory(target);
            var arg = widObj || target;
            var chat = null;
            var createMod = requireMod('WAWebCreateChat');
            if (createMod) {
              try {
                var cfn = typeof createMod === 'function' ? createMod :
                  (typeof createMod.createChat === 'function'
                    ? createMod.createChat :
                    (typeof createMod.default === 'function'
                      ? createMod.default : null));
                if (cfn) {
                  var created = await cfn(arg);
                  if (created) {
                    var createdId = str(created.id || created.__x_id) || target;
                    chat = findChat(cols, createdId) || null;
                  }
                }
              } catch (e) {}
            }
            if (!chat) {
              var findMod = requireMod('WAWebFindChatAction');
              if (findMod) {
                try {
                  var ffn = typeof findMod === 'function' ? findMod :
                    (typeof findMod.findChat === 'function'
                      ? findMod.findChat :
                      (typeof findMod.default === 'function'
                        ? findMod.default : null));
                  if (ffn) {
                    var found = await ffn(arg);
                    if (found) {
                      var foundId = str(found.id || found.__x_id) || target;
                      chat = findChat(cols, foundId) || null;
                    }
                  }
                } catch (e) {}
              }
            }
            if (!chat) {
              try {
                if (cols.Chat && typeof cols.Chat.findOrCreateLatestChat === 'function') {
                  var latest = await cols.Chat.findOrCreateLatestChat(arg);
                  if (latest) {
                    var latestId = str(latest.id || latest.__x_id);
                    chat = (latestId && findChat(cols, latestId)) || latest;
                  }
                }
              } catch (e) {}
            }
            if (!chat) {
              try {
                if (cols.Chat && typeof cols.Chat.findOrCreateChat === 'function') {
                  var ensured = await cols.Chat.findOrCreateChat(arg);
                  if (ensured) {
                    var ensuredId = str(ensured.id || ensured.__x_id);
                    chat = (ensuredId && findChat(cols, ensuredId)) || ensured;
                  }
                }
              } catch (e) {}
            }
            if (!chat) {
              try {
                if (cols.Chat && typeof cols.Chat.gadd === 'function') {
                  var data = { id: arg };
                  if (name) { data.__x_name = name; }
                  var added = cols.Chat.gadd(data);
                  if (added) {
                    var addedId = str(added.id || added.__x_id);
                    chat = (addedId && findChat(cols, addedId)) || added;
                  }
                }
              } catch (e) {}
            }
            if (chat) { return chat; }
            return findChat(cols, target);
          }

          async function startChatAction(phone, mode, requestId) {
            var startedMode = mode || 'chat';
            function finish(ok, error, chatId, name, phoneOut) {
              post({
                type: 'start-chat-result',
                requestId: requestId || '',
                ok: !!ok,
                error: error || '',
                chatId: chatId || '',
                name: name || '',
                phone: phoneOut || '',
                mode: startedMode
              });
            }
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { throw new Error('store not ready'); }
              var raw = String(phone == null ? '' : phone).trim();
              var digits = '';
              try {
                var search = requireMod('WAWebPhoneNumberSearch');
                if (search && typeof search.numberSearch === 'function') {
                  digits = str(search.numberSearch(raw));
                }
              } catch (e) { digits = ''; }
              if (!digits) { digits = raw.replace(/\D/g, ''); }
              if (digits.length < 6 || digits.length > 15) {
                throw new Error('Enter a valid phone number with country code');
              }
              var phoneOut = '+' + digits;
              var widStr = '';
              var chat = findChatByPhone(cols, digits, '');
              var name = '';
              if (chat) {
                var existingContact = contactOf(cols, chat);
                name = str(chat.name || chat.formattedTitle) ||
                  str(existingContact && (
                    existingContact.name || existingContact.shortName
                  ));
              } else {
                var existsMod = requireMod('WAWebQueryExistsJob');
                var queried = null;
                if (existsMod) {
                  try {
                    if (typeof existsMod.queryPhoneExists === 'function') {
                      queried = await existsMod.queryPhoneExists(phoneOut);
                    } else if (typeof existsMod.queryPhoneExistsDeferred === 'function') {
                      queried = await existsMod.queryPhoneExistsDeferred(phoneOut);
                    } else if (typeof existsMod.queryExist === 'function') {
                      queried = await existsMod.queryExist({
                        type: 'phone', phone: phoneOut
                      });
                    }
                  } catch (e) {
                    throw new Error(
                      'Lookup failed: ' + actionErrorText(e)
                    );
                  }
                }
                var res = queried && queried.result ? queried.result : queried;
                if (res && typeof res !== 'object') { res = null; }
                if (!res || (!res.wid && !res.id)) {
                  var fallbackContact = null;
                  try {
                    if (cols.Contact && typeof cols.Contact.get === 'function') {
                      fallbackContact = cols.Contact.get(digits + '@c.us');
                    }
                  } catch (e) {}
                  if (fallbackContact) {
                    res = {
                      wid: str(fallbackContact.id) || (digits + '@c.us')
                    };
                  }
                }
                if (!res || (!res.wid && !res.id)) {
                  throw new Error('No WhatsApp account found for ' + phoneOut);
                }
                widStr = str(res.wid || res.id) || (digits + '@c.us');
                var foundChat = findChatByPhone(cols, digits, widStr);
                if (foundChat) {
                  chat = foundChat;
                } else {
                  chat = await ensureChatForWid(cols, widStr, '');
                  if (!chat && widStr.slice(-4) !== '@c.us') {
                    chat = await ensureChatForWid(cols, digits + '@c.us', '');
                  }
                }
                if (chat) {
                  var cc = contactOf(cols, chat);
                  name = str(chat.name || chat.formattedTitle) ||
                    str(cc && (cc.name || cc.shortName || cc.verifiedName)) || '';
                }
              }
              var finalChatId = chat ? str(chat.id) : (widStr || (digits + '@c.us'));
              if (!name) { name = phoneOut; }
              try {
                chatsSnapshot(cols);
                chatListsSnapshot(cols);
              } catch (e) {}
              finish(true, '', finalChatId, name, phoneOut);
            } catch (e) {
              finish(
                false,
                actionErrorText(e),
                '',
                '',
                String(phone == null ? '' : phone)
              );
            }
          }

          async function createGroupAction(subject, memberIdsCsv, requestId) {
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { throw new Error('store not ready'); }
              var title = String(subject == null ? '' : subject).trim();
              if (!title) { throw new Error('Group name is required'); }
              var ids = parseMemberIdsCsv(memberIdsCsv);
              if (!ids.length) { throw new Error('Add at least one member'); }
              var me = meAccounts(cols);
              var contacts = [];
              var seen = {};
              for (var i = 0; i < ids.length; i++) {
                var jid = normalizeMemberJid(ids[i]);
                if (!jid || seen[jid]) { continue; }
                seen[jid] = true;
                if (jid === me.pn || jid === me.lid) { continue; }
                var baseContact = null;
                try {
                  if (cols.Contact && typeof cols.Contact.get === 'function') {
                    baseContact = cols.Contact.get(jid);
                  }
                } catch (e) { baseContact = null; }
                var wid = userWidFactory(jid);
                if (!baseContact && !wid) { continue; }
                var useContact = baseContact;
                if (baseContact) {
                  var hasWidField = false;
                  try {
                    hasWidField = !!(baseContact.lid || baseContact.phoneNumber);
                  } catch (e) {}
                  if (!hasWidField) {
                    useContact = {
                      id: baseContact.id || wid,
                      name: str(baseContact.name) || str(baseContact.shortName) || ''
                    };
                    if (jid.slice(-4) === '@lid') {
                      useContact.lid = wid;
                    } else {
                      useContact.phoneNumber = wid;
                    }
                  }
                } else {
                  useContact = { id: wid, name: '' };
                  if (jid.slice(-4) === '@lid') {
                    useContact.lid = wid;
                  } else {
                    useContact.phoneNumber = wid;
                  }
                }
                if (useContact) { contacts.push(useContact); }
              }
              if (!contacts.length) {
                throw new Error('Add at least one member');
              }
              var job = requireMod('WAWebGroupCreateJob');
              if (!job || typeof job.createGroup !== 'function') {
                throw new Error('group creation unavailable');
              }
              var groupArgs = {
                title: title,
                announce: false,
                memberAddMode: false,
                memberLinkMode: false,
                memberShareGroupHistoryMode: false,
                membershipApprovalMode: false,
                restrict: false,
                parentGroupId: undefined,
                ephemeralDuration: 0,
                membershipForm: null
              };
              var created = await job.createGroup(groupArgs, contacts, []);
              var groupId = '';
              if (created) {
                if (created.wid) { groupId = str(created.wid); }
                else if (created.id) { groupId = str(created.id); }
                else if (created.__x_id) { groupId = str(created.__x_id); }
              }
              if (!groupId) { throw new Error('group id missing'); }
              var createdName = str(created && created.subject) || title;
              post({
                type: 'chat-action-result',
                chatId: groupId,
                action: 'create_group',
                ok: true,
                error: '',
                requestId: requestId || '',
                removedChatIds: [],
                resultChatId: groupId,
                resultName: createdName
              });
              refreshGroupViews(cols, '');
            } catch (e) {
              post({
                type: 'chat-action-result',
                chatId: '',
                action: 'create_group',
                ok: false,
                error: actionErrorText(e),
                requestId: requestId || '',
                removedChatIds: [],
                resultChatId: '',
                resultName: ''
              });
            }
          }

          async function chatAction(action, chatId, requestId, memberIds, subject, description) {
            var cols = window.__WAVI_COLS__;
            var removedIds = [];
            var resultChatId = '';
            var resultName = '';
            var refreshDetail = false;
            try {
              if (!cols) { throw new Error('store not ready'); }
              var chat = findChat(cols, chatId);
              if (!chat) { throw new Error('chat not found'); }
              if (action === 'delete_chat') {
                var kind = detailKindOf(chat);
                if (kind === 'community') {
                  removedIds = await deleteCommunityAction(
                    cols, chat, groupMetadataOf(chat)
                  );
                } else if (kind === 'group') {
                  removedIds = await deleteGroupAction(cols, chat);
                } else {
                  var deleted = await sendDeleteChat(chat);
                  if (!deleted) { throw new Error('could not delete chat'); }
                  removedIds = [str(chat.id)];
                }
              } else if (action === 'delete_contact') {
                removedIds = await deleteContactAction(cols, chat);
              } else if (action === 'exit_group') {
                removedIds = await exitGroupAction(cols, chat);
              } else if (action === 'delete_group') {
                removedIds = await deleteGroupAction(cols, chat);
              } else if (action === 'exit_community') {
                removedIds = await exitCommunityAction(
                  cols, chat, groupMetadataOf(chat)
                );
              } else if (action === 'delete_community') {
                removedIds = await deleteCommunityAction(
                  cols, chat, groupMetadataOf(chat)
                );
              } else if (action === 'add_members') {
                var addChat = requireGroupChat(cols, chatId);
                await addGroupMembersAction(
                  cols, addChat, parseMemberIdsCsv(memberIds)
                );
                refreshDetail = true;
              } else if (action === 'remove_member') {
                var removeChat = requireGroupChat(cols, chatId);
                await removeGroupMembersAction(
                  cols, removeChat, parseMemberIdsCsv(memberIds)
                );
                refreshDetail = true;
              } else if (action === 'promote_member') {
                var promoteChat = requireGroupChat(cols, chatId);
                await promoteGroupMembersAction(
                  cols, promoteChat, parseMemberIdsCsv(memberIds)
                );
                refreshDetail = true;
              } else if (action === 'demote_member') {
                var demoteChat = requireGroupChat(cols, chatId);
                await demoteGroupMembersAction(
                  cols, demoteChat, parseMemberIdsCsv(memberIds)
                );
                refreshDetail = true;
              } else if (action === 'set_subject') {
                var subjectChat = requireGroupChat(cols, chatId);
                await setGroupSubjectAction(cols, subjectChat, subject);
                refreshDetail = true;
              } else if (action === 'set_description') {
                var descChat = requireGroupChat(cols, chatId);
                await setGroupDescriptionAction(cols, descChat, description);
                refreshDetail = true;
              } else if (action === 'delete_group_photo') {
                var photoChat = requireGroupChat(cols, chatId);
                await deleteGroupPhotoAction(cols, photoChat);
                refreshDetail = true;
              } else {
                throw new Error('unsupported action');
              }
              post({
                type: 'chat-action-result',
                chatId: str(chatId),
                action: action,
                ok: true,
                error: '',
                requestId: requestId || '',
                removedChatIds: removedIds || [],
                resultChatId: resultChatId || '',
                resultName: resultName || ''
              });
              if (refreshDetail) {
                refreshGroupViews(cols, str(chatId));
              } else {
                setTimeout(function () {
                  try { chatsSnapshot(cols); } catch (e) {}
                }, 700);
              }
            } catch (e) {
              post({
                type: 'chat-action-result',
                chatId: str(chatId),
                action: action,
                ok: false,
                error: actionErrorText(e),
                requestId: requestId || '',
                removedChatIds: removedIds || [],
                resultChatId: resultChatId || '',
                resultName: resultName || ''
              });
            }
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
            setInterval(function () {
              try { pollCallState(); } catch (e) {}
            }, 1000);
            chatsSnapshot(cols);
            try { chatListsSnapshot(cols); } catch (e) {}
            statusesSnapshot(cols);
            try { profileSnapshot(); } catch (e) {}
            [1500, 5000, 12000, 25000, 60000].forEach(function (delay) {
              setTimeout(function () {
                try { profileSnapshot(); } catch (e) {}
              }, delay);
            });

            var profilePending = null;
            function scheduleProfile() {
              if (profilePending) { return; }
              profilePending = setTimeout(function () {
                profilePending = null;
                try { profileSnapshot(); } catch (e) {}
              }, 800);
            }
            function onOwnProfileModelChange(model) {
              try {
                var id = model && model.id ? str(model.id) : '';
                var me = meAccounts(cols);
                if (!id || id === me.pn || id === me.lid) { scheduleProfile(); }
              } catch (e) {
                scheduleProfile();
              }
            }
            try { cols.Contact.on('change', onOwnProfileModelChange); } catch (e) {}
            try { cols.ProfilePicThumb.on('change', onOwnProfileModelChange); } catch (e) {}

            var pending = null;
            function scheduleChats() {
              if (pending) { return; }
              pending = setTimeout(function () {
                pending = null;
                chatsSnapshot(cols);
                try { chatListsSnapshot(cols); } catch (e) {}
              }, 5000);
            }

            var statusesPending = null;
            function scheduleStatuses() {
              if (statusesPending) { return; }
              statusesPending = setTimeout(function () {
                statusesPending = null;
                statusesSnapshot(cols);
              }, 1500);
            }

            try { cols.Chat.on('change', scheduleChats); } catch (e) {}
            try { cols.Chat.on('add', scheduleChats); } catch (e) {}
            try { cols.Chat.on('remove', scheduleChats); } catch (e) {}
            try {
              if (cols.Label && cols.Label.on) {
                cols.Label.on('change', scheduleChats);
                cols.Label.on('add', scheduleChats);
                cols.Label.on('remove', scheduleChats);
              }
            } catch (e) {}
            try {
              if (cols.FavoriteCollection && cols.FavoriteCollection.on) {
                cols.FavoriteCollection.on('change', scheduleChats);
                cols.FavoriteCollection.on('add', scheduleChats);
                cols.FavoriteCollection.on('remove', scheduleChats);
              }
            } catch (e) {}
            var newsletterBound = false;
            function bindNewsletters() {
              if (newsletterBound) { return true; }
              try {
                if (!cols.WAWebNewsletterCollection ||
                    !cols.WAWebNewsletterCollection.on) { return false; }
                newsletterBound = true;
                cols.WAWebNewsletterCollection.on('change', scheduleChats);
                cols.WAWebNewsletterCollection.on('add', scheduleChats);
                cols.WAWebNewsletterCollection.on('remove', scheduleChats);
                setTimeout(function () {
                  try { chatsSnapshot(cols); } catch (e) {}
                }, 500);
                return true;
              } catch (e) { return false; }
            }
            if (!bindNewsletters()) {
              var newsletterTimer = setInterval(function () {
                if (bindNewsletters()) { clearInterval(newsletterTimer); }
              }, 1200);
            }
            try {
              if (cols.ProfilePicThumb && cols.ProfilePicThumb.on) {
                cols.ProfilePicThumb.on('change', scheduleChats);
              }
            } catch (e) {}
            try {
              if (cols.Status && cols.Status.on) {
                cols.Status.on('change', scheduleStatuses);
                cols.Status.on('add', scheduleStatuses);
                cols.Status.on('remove', scheduleStatuses);
              }
            } catch (e) {}

            try {
              if (cols.Msg && cols.Msg.on) {
                cols.Msg.on('add', function (msg) {
                  if (postMessage(msg, 'add')) { scheduleChats(); }
                });
                cols.Msg.on('change', function (msg) {
                  postMessage(msg, 'change');
                  try {
                    if (str(msg && msg.type) === 'call_log') { scheduleChats(); }
                  } catch (e) {}
                });
              }
            } catch (e) {}

            try {
              if (cols.Reactions && cols.Reactions.on) {
                var reactionsPending = null;
                var scheduleReactionRefresh = function () {
                  if (reactionsPending) { return; }
                  reactionsPending = setTimeout(function () {
                    reactionsPending = null;
                    try {
                      var chatIds = Object.keys(messageSnapshotRequests);
                      for (var r = 0; r < chatIds.length; r++) {
                        try {
                          messagesSnapshot(
                            cols, chatIds[r], messageSnapshotRequests[chatIds[r]]
                          );
                        } catch (e) {}
                      }
                    } catch (e) {}
                    try { statusesSnapshot(cols); } catch (e) {}
                  }, 350);
                };
                cols.Reactions.on('add', scheduleReactionRefresh);
                cols.Reactions.on('change', scheduleReactionRefresh);
                cols.Reactions.on('remove', scheduleReactionRefresh);
              }
            } catch (e) {}

            setInterval(function () {
              chatsSnapshot(cols);
              try { chatListsSnapshot(cols); } catch (e) {}
            }, 60000);
            setInterval(function () { statusesSnapshot(cols); }, 30000);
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

          window.__WAVI_SEND_TEXT__ = function (
            chatId, text, quotedMessageId, requestId
          ) {
            try {
              sendText(chatId, text, quotedMessageId, requestId);
            } catch (e) {
              post({
                type: 'send-result',
                chatId: chatId,
                ok: false,
                error: sendErrorText(e),
                requestId: requestId
              });
            }
          };

          window.__WAVI_FORWARD_MESSAGE__ = function (chatId, messageId, targetChatId) {
            forwardMessage(chatId, messageId, targetChatId);
          };

          window.__WAVI_REACT_MESSAGE__ = function (chatId, messageId, reaction) {
            reactMessage(chatId, messageId, reaction);
          };

          window.__WAVI_DELETE_MESSAGE__ = function (chatId, messageId, forEveryone) {
            deleteMessage(chatId, messageId, !!forEveryone);
          };

          window.__WAVI_SEND_MEDIA__ = function (
            chatId, url, mime, fileName, caption, asVoice, asDocument, requestId
          ) {
            sendMedia(
              chatId, url, mime, fileName, caption, asVoice, asDocument, requestId
            )
              .catch(function (e) {
                post({
                  type: 'send-result',
                  chatId: chatId,
                  ok: false,
                  error: sendErrorText(e),
                  requestId: requestId
                });
              });
          };

          window.__WAVI_MARK_READ__ = function (chatId) {
            try {
              markChatRead(chatId);
            } catch (e) {}
          };

          window.__WAVI_DOWNLOAD_MEDIA__ = function (chatId, messageId, requestId) {
            try {
              downloadMedia(chatId, messageId, requestId).catch(function (e) {
                mediaError(chatId, messageId, requestId, sendErrorText(e));
              });
            } catch (e) {
              mediaError(chatId, messageId, requestId, sendErrorText(e));
            }
          };

          window.__WAVI_CALL_START__ = function (chatId, isVideo) {
            startCall(chatId, isVideo).catch(function (e) {
              postCallFailure(sendErrorText(e));
            });
          };

          window.__WAVI_CALL_ACCEPT__ = function () {
            acceptCall().catch(function (e) {
              postCallState('failed', activeCallModel(), sendErrorText(e));
            });
          };

          window.__WAVI_CALL_REJECT__ = function () {
            rejectCall().catch(function (e) {
              postCallState('failed', activeCallModel(), sendErrorText(e));
            });
          };

          window.__WAVI_CALL_END__ = function () {
            endCall().catch(function (e) {
              postCallState('failed', activeCallModel(), sendErrorText(e));
            });
          };

          window.__WAVI_CALL_MUTE__ = function (muted) {
            setCallMuted(muted).catch(function (e) {
              postCallState('failed', activeCallModel(), sendErrorText(e));
            });
          };

          window.__WAVI_PROFILE_GET__ = function () {
            try { profileSnapshot(); } catch (e) {}
          };

          window.__WAVI_PROFILE_SET_NAME__ = function (name, requestId) {
            try {
              updateProfileName(name, requestId);
            } catch (e) {
              postProfileUpdate('name', false, sendErrorText(e), requestId);
            }
          };

          window.__WAVI_PROFILE_SET_ABOUT__ = function (text, emoji, requestId) {
            try {
              updateProfileAbout(text, emoji, requestId);
            } catch (e) {
              postProfileUpdate('about', false, sendErrorText(e), requestId);
            }
          };

          window.__WAVI_PROFILE_SET_PHOTO__ = function (url, requestId) {
            try {
              setProfilePhoto(url, requestId);
            } catch (e) {
              postProfileUpdate('photo', false, sendErrorText(e), requestId);
            }
          };

          window.__WAVI_PROFILE_DELETE_PHOTO__ = function (requestId) {
            try {
              deleteProfilePhoto(requestId);
            } catch (e) {
              postProfileUpdate('delete_photo', false, sendErrorText(e), requestId);
            }
          };

          window.__WAVI_LOGOUT__ = function () {
            try {
              logout();
            } catch (e) {
              post({ type: 'logout-result', ok: false, error: sendErrorText(e) });
            }
          };

          window.__WAVI_CHAT_DETAIL__ = function (chatId, requestId) {
            chatDetail(chatId, requestId).catch(function (e) {
              post({
                type: 'chat-detail',
                chatId: chatId,
                requestId: requestId || '',
                ok: false,
                error: sendErrorText(e)
              });
            });
          };

          window.__WAVI_CHAT_LISTS__ = function () {
            try {
              var cols = window.__WAVI_COLS__;
              if (cols) { chatListsSnapshot(cols); }
            } catch (e) {}
          };

          window.__WAVI_CHAT_ACTION__ = function (
            action, chatId, requestId, memberIds, subject, description
          ) {
            chatAction(
              action, chatId, requestId, memberIds, subject, description
            ).catch(function (e) {
              post({
                type: 'chat-action-result',
                chatId: chatId || '',
                action: action,
                ok: false,
                error: actionErrorText(e),
                requestId: requestId || '',
                removedChatIds: [],
                resultChatId: '',
                resultName: ''
              });
            });
          };

          window.__WAVI_GROUP_SET_PHOTO__ = function (url, chatId, requestId) {
            try {
              var cols = window.__WAVI_COLS__;
              if (!cols) { throw new Error('store not ready'); }
              var chat = requireGroupChat(cols, chatId);
              setGroupPhotoAction(cols, chat, url, requestId);
            } catch (e) {
              post({
                type: 'chat-action-result',
                chatId: chatId || '',
                action: 'set_group_photo',
                ok: false,
                error: actionErrorText(e),
                requestId: requestId || '',
                removedChatIds: [],
                resultChatId: '',
                resultName: ''
              });
            }
          };

          window.__WAVI_START_CHAT__ = function (phone, mode, requestId) {
            startChatAction(phone, mode, requestId).catch(function (e) {
              post({
                type: 'start-chat-result',
                requestId: requestId || '',
                ok: false,
                error: actionErrorText(e),
                chatId: '',
                name: '',
                phone: String(phone == null ? '' : phone),
                mode: mode || 'chat'
              });
            });
          };

          window.__WAVI_CREATE_GROUP__ = function (subject, memberIds, requestId) {
            createGroupAction(subject, memberIds, requestId).catch(function (e) {
              post({
                type: 'chat-action-result',
                chatId: '',
                action: 'create_group',
                ok: false,
                error: actionErrorText(e),
                requestId: requestId || '',
                removedChatIds: [],
                resultChatId: '',
                resultName: ''
              });
            });
          };

          init();
        })();
    """.trimIndent()
}
