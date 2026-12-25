// Runs inside the chat page. Holding the grip presses the chat's own microphone button; letting go sends the words.
// Pictures come in here too (grip.picture), so words and pictures never get in each other's way.
// It presses only: Dictate, Stop dictation, Send, and Send now for a waiting message. Approvals are for the user to click.
if (!window.grip) window.grip = (() => {
  const wait = ms => new Promise(r => setTimeout(r, ms));
  const until = async (test, ms) => { for (const end = Date.now() + ms; Date.now() < end; await wait(20)) if (test()) return true; return !!test(); };
  const button = name => [...document.querySelectorAll('button')].filter(b => b.offsetParent && b.ariaLabel === name && !b.disabled).pop();
  const press = name => { const b = button(name); if (b) b.click(); return !!b; };
  const box = () => [...document.querySelectorAll('[contenteditable="true"], textarea')].filter(e => e.offsetParent).pop();
  const words = () => { const b = box(); return b ? (b.innerText || b.value || '').trim() : ''; };
  const g = { result: 'none', open: false, complete: false, closed: false, shot: 'none' };
  let before = '', turn = 0, recorded = null, latest = null;

  // Listens to the page's own speech connection: only there it says when the text is complete.
  const Real = window.WebSocket;
  window.WebSocket = new Proxy(Real, { construct(T, a) {
    const s = new T(...a);
    if (String(a[0]).includes('speech_to_text')) {
      g.open = g.complete = g.closed = false; latest = s;
      s.addEventListener('close', () => { if (latest === s) g.closed = true; });
      s.addEventListener('open', () => { g.open = true; });
      s.addEventListener('message', m => { if (typeof m.data === 'string' && m.data.includes('"TranscriptStreamEnd"') && m.data.includes('"complete":true')) g.complete = true; });
    }
    return s;
  } });

  // For a second try the page gets the recording instead of the microphone.
  const real = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
  navigator.mediaDevices.getUserMedia = async want => {
    // the page asks twice, the first time only to see if it may, and then stops that one: so a copy each time
    return recorded && want && want.audio ? recorded.stream.clone() : real(want);
  };

  g.start = () => {
    turn++; recorded = null; g.open = g.complete = g.closed = false; before = words();
    press('Stop dictation');                               // a second try may still be running: what the user says now comes first
    g.result = press('Dictate') ? 'listening' : 'failed: no microphone button';
  };

  // The connection failed: once more with the recording, as if the user said it again.
  g.again = async wav => {
    const mine = ++turn;
    g.result = 'working'; g.open = g.complete = g.closed = false; before = words();
    const audio = new AudioContext();
    try {
      const sound = await audio.decodeAudioData(Uint8Array.from(atob(wav), c => c.charCodeAt(0)).buffer);
      const from = audio.createBufferSource(), to = audio.createMediaStreamDestination();
      from.buffer = sound; from.connect(to);
      if (!await until(() => button('Dictate') || mine !== turn, 2000) || mine !== turn) return;
      recorded = to;
      press('Dictate');
      if (!await until(() => g.open || mine !== turn, 12000)) { press('Stop dictation'); g.result = 'failed: no connection'; return; }
      if (mine !== turn) return;
      const ended = new Promise(r => { from.onended = r; });
      from.start();
      await ended; await wait(200);
      if (mine === turn) { g.result = 'listening'; await g.stop(); }
    } catch (e) { if (mine === turn) g.result = 'failed: ' + e.message; }
    finally { if (mine === turn) recorded = null; audio.close(); }
  };

  g.stop = async () => {
    if (g.result !== 'listening') return;
    const mine = turn, began = Date.now();
    g.result = 'working';
    const fail = why => { if (mine === turn) { putBack(); g.result = 'failed: ' + why; } };
    // Generous, because Wi-Fi can stall for seconds; a connection that is really gone ends the waiting at once.
    if (!await until(() => g.open || g.complete, 8000)) { press('Stop dictation'); return fail('no connection'); }
    if (!g.complete) await wait(100);                      // letting go before it is connected loses everything
    press('Stop dictation');
    await until(() => g.complete || g.closed, 8000);
    if (!await until(() => g.complete, 300)) return fail('the text did not come');
    if (!await until(() => words() !== before && button('Send'), 1000)) return fail('nothing heard');
    if (coming.size) await until(() => [...coming].every(there) && button('Send'), 5000);      // a picture on its way goes with these words
    await wait(40);                                        // the page writes the last correction
    press('Send');
    if (!await until(() => !words(), 1500)) { g.result = 'stuck'; return; }
    g.result = 'sent'; g.took = Date.now() - began;
    sendNow();
  };

  const sendNow = async () => {
    if (await until(() => document.querySelector('[data-testid="awaiting-turn-send-now"]'), 4000)) {
      const b = document.querySelector('[data-testid="awaiting-turn-send-now"]');
      if (!b.disabled && !/anyway/i.test(b.innerText)) b.click();
    }
  };

  // Pictures the user took: sent right away, or with the words when the user is talking.
  const coming = new Set();
  const there = name => [...document.querySelectorAll('button')].some(b => b.offsetParent && /^remove/i.test(b.ariaLabel || '') && b.ariaLabel.includes(name));
  const talking = () => g.result === 'listening' || g.result === 'working';
  let sending = false;

  g.picture = async (name, type, data) => {
    const b = box();
    if (!b) { g.shot = 'failed: no chat'; return; }
    g.shot = 'waiting';
    const raw = Uint8Array.from(atob(data), c => c.charCodeAt(0)), t = new DataTransfer();
    t.items.add(new File([raw], name, { type }));
    coming.add(name);
    b.focus(); b.dispatchEvent(new ClipboardEvent('paste', { clipboardData: t, bubbles: true, cancelable: true }));
    if (!await until(() => there(name) || !coming.has(name), 8000)) { coming.delete(name); g.shot = 'failed: not taken'; return; }
    if (sending) return;                                   // the loop below is already running and takes this one along
    sending = true;
    try { g.shot = await sendPictures(); } finally { sending = false; coming.clear(); }
  };

  const sendPictures = async () => {
    for (const end = Date.now() + 120000; Date.now() < end; await wait(50)) {
      if (talking()) continue;
      if (![...coming].some(there)) return 'sent';         // they went with the words
      if (words()) return 'kept';                          // the user is typing something: it stays with that
      if (![...coming].every(there) || !button('Send')) continue;
      press('Send');
      if (!await until(() => ![...coming].some(there), 3000)) return 'failed: not sent';
      sendNow();
      return 'sent';
    }
    return 'failed: upload';
  };

  // Half a sentence must not stay in the box: it would be sent twice.
  const putBack = () => {
    const b = box(); if (!b || words() === before) return;
    b.focus(); document.execCommand('selectAll'); document.execCommand('delete');
    if (before) document.execCommand('insertText', false, before);
  };
  return g;
})();
