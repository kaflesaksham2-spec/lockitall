// LockItAll site: account sign-in, feedback form, account deletion.
// Uses Firebase Authentication (email/password and Google) and Cloud Firestore.
// The Firebase SDK is loaded on demand so the rest of the page stays light.
import { firebaseConfig } from "./firebase-config.js";

const SDK = "https://www.gstatic.com/firebasejs/13.5.1/";
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const MIN_PASSWORD = 8;
const MIN_MESSAGE = 5;
const MAX_MESSAGE = 2000;

const $ = (id) => document.getElementById(id);

const ui = {
  loading: $("auth-loading"),
  error: $("auth-error"),
  errorText: $("auth-error-text"),
  signedOut: $("auth-signed-out"),
  signedIn: $("auth-signed-in"),
  accountMessage: $("account-message"),
  tabSignin: $("tab-signin"),
  tabSignup: $("tab-signup"),
  signinForm: $("panel-signin"),
  signupForm: $("panel-signup"),
  googleButton: $("google-button"),
  accountEmail: $("account-email"),
  signOut: $("sign-out"),
  feedbackForm: $("feedback-form"),
  feedbackMessage: $("feedback-message"),
  counter: $("message-counter"),
  deleteOpen: $("delete-open"),
  deleteConfirm: $("delete-confirm"),
  deleteConfirmButton: $("delete-confirm-button"),
  deleteCancel: $("delete-cancel"),
  deleteError: $("delete-error")
};

let sdk = null;
let auth = null;
let db = null;

// ---------- Small UI helpers ----------

function show(el, visible) {
  if (el) el.hidden = !visible;
}

function setMessage(text, kind) {
  const el = ui.accountMessage;
  if (!el) return;
  if (!text) {
    el.hidden = true;
    el.textContent = "";
    el.className = "msg";
    return;
  }
  el.textContent = text;
  el.className = "msg" + (kind === "err" ? " msg-err" : "");
  el.hidden = false;
}

function setFieldError(input, errorEl, message) {
  if (!input || !errorEl) return;
  if (message) {
    errorEl.textContent = message;
    errorEl.hidden = false;
    input.setAttribute("aria-invalid", "true");
  } else {
    errorEl.textContent = "";
    errorEl.hidden = true;
    input.removeAttribute("aria-invalid");
  }
}

function setFormError(el, message) {
  if (!el) return;
  el.textContent = message || "";
  el.hidden = !message;
}

function setBusy(button, busy) {
  if (!button) return;
  if (busy) {
    if (!button.dataset.idleHtml) button.dataset.idleHtml = button.innerHTML;
    button.disabled = true;
    button.setAttribute("aria-busy", "true");
    const label = button.dataset.busyText;
    const textNode = Array.from(button.children).find((c) => c.tagName === "SPAN" && c.textContent.trim().length > 0) || button;
    if (label) {
      if (textNode === button) button.textContent = label;
      else textNode.textContent = label;
    }
  } else {
    button.disabled = false;
    button.removeAttribute("aria-busy");
    if (button.dataset.idleHtml) {
      button.innerHTML = button.dataset.idleHtml;
      delete button.dataset.idleHtml;
    }
  }
}

function switchView(view, tab) {
  show(ui.loading, false);
  show(ui.error, false);
  show(ui.signedOut, view === "out");
  show(ui.signedIn, view === "in");
  if (view === "out") {
    selectTab(tab || "signin");
    if (ui.feedbackForm) ui.feedbackForm.reset();
    updateCounter();
  }
  if (view === "in") resetDeleteConfirm();
}

function selectTab(name) {
  const isSignin = name === "signin";
  if (!ui.tabSignin || !ui.tabSignup) return;
  ui.tabSignin.setAttribute("aria-selected", isSignin ? "true" : "false");
  ui.tabSignup.setAttribute("aria-selected", isSignin ? "false" : "true");
  ui.tabSignin.tabIndex = isSignin ? 0 : -1;
  ui.tabSignup.tabIndex = isSignin ? -1 : 0;
  show(ui.signinForm, isSignin);
  show(ui.signupForm, !isSignin);
  setFormError($("signin-error"), "");
  setFormError($("signup-error"), "");
}

function resetDeleteConfirm() {
  show(ui.deleteConfirm, false);
  setFormError(ui.deleteError, "");
  const btn = ui.deleteConfirmButton;
  if (btn && btn.dataset.idleHtml) setBusy(btn, false);
}

function updateCounter() {
  if (!ui.feedbackMessage || !ui.counter) return;
  const n = ui.feedbackMessage.value.length;
  ui.counter.textContent = n + " / " + MAX_MESSAGE;
  ui.counter.classList.toggle("near", n >= MAX_MESSAGE * 0.9 && n < MAX_MESSAGE);
  ui.counter.classList.toggle("over", n > MAX_MESSAGE);
}

function authErrorText(code) {
  switch (code) {
    case "auth/invalid-email":
      return "That email address does not look right.";
    case "auth/missing-password":
      return "Enter your password.";
    case "auth/weak-password":
      return "Use at least " + MIN_PASSWORD + " characters for your password.";
    case "auth/email-already-in-use":
      return "There is already an account for this email. Try signing in instead.";
    case "auth/invalid-credential":
    case "auth/invalid-login-credentials":
    case "auth/wrong-password":
    case "auth/user-not-found":
      return "Email or password is not correct.";
    case "auth/too-many-requests":
      return "Too many tries. Wait a minute and try again.";
    case "auth/network-request-failed":
      return "No connection. Check your internet and try again.";
    case "auth/operation-not-allowed":
      return "That sign-in method is turned off right now. Try the other one, or email the builder.";
    case "auth/popup-closed-by-user":
    case "auth/cancelled-popup-request":
      return "Google sign-in was closed before it finished.";
    case "auth/popup-blocked":
      return "Your browser blocked the Google popup. Allow popups for this site and try again.";
    case "auth/unauthorized-domain":
      return "Sign-in is not allowed from this address yet.";
    case "auth/user-disabled":
      return "This account has been disabled.";
    case "auth/requires-recent-login":
      return "For your safety, sign in again and then try once more.";
    case "auth/user-token-expired":
      return "Your session ended. Sign in again.";
    default:
      return "Something went wrong. Try again, or email kaflesaksham2@gmail.com.";
  }
}

function firestoreErrorText(code) {
  switch (code) {
    case "permission-denied":
    case "unauthenticated":
      return "Your note was not saved. Sign in again and retry.";
    case "unavailable":
    case "deadline-exceeded":
      return "No connection. Your note was not sent.";
    case "resource-exhausted":
      return "Too many notes for now. Try again later.";
    default:
      return "Your note was not saved. Try again, or email kaflesaksham2@gmail.com.";
  }
}

function showUnavailable() {
  show(ui.loading, false);
  show(ui.signedOut, false);
  show(ui.signedIn, false);
  show(ui.error, true);
}

// ---------- Validation ----------

function validEmail(value) {
  return EMAIL_RE.test(value);
}

// ---------- Account actions ----------

async function handleSignIn(ev) {
  ev.preventDefault();
  const emailInput = $("signin-email");
  const passInput = $("signin-password");
  const email = emailInput.value.trim();
  const password = passInput.value;
  let ok = true;

  setFormError($("signin-error"), "");
  if (!validEmail(email)) {
    setFieldError(emailInput, $("signin-email-error"), "Enter your email address.");
    ok = false;
  } else {
    setFieldError(emailInput, $("signin-email-error"), "");
  }
  if (!password) {
    setFieldError(passInput, $("signin-password-error"), "Enter your password.");
    ok = false;
  } else {
    setFieldError(passInput, $("signin-password-error"), "");
  }
  if (!ok) {
    (emailInput.getAttribute("aria-invalid") ? emailInput : passInput).focus();
    return;
  }

  const btn = ui.signinForm.querySelector('button[type="submit"]');
  setBusy(btn, true);
  try {
    await sdk.signInWithEmailAndPassword(auth, email, password);
    setMessage("Signed in. You can send feedback below.", "ok");
  } catch (err) {
    setFormError($("signin-error"), authErrorText(err && err.code));
  } finally {
    setBusy(btn, false);
  }
}

async function handleSignUp(ev) {
  ev.preventDefault();
  const emailInput = $("signup-email");
  const passInput = $("signup-password");
  const email = emailInput.value.trim();
  const password = passInput.value;
  let ok = true;

  setFormError($("signup-error"), "");
  if (!validEmail(email)) {
    setFieldError(emailInput, $("signup-email-error"), "Enter a valid email address.");
    ok = false;
  } else {
    setFieldError(emailInput, $("signup-email-error"), "");
  }
  if (password.length < MIN_PASSWORD) {
    setFieldError(passInput, $("signup-password-error"), "Use at least " + MIN_PASSWORD + " characters.");
    ok = false;
  } else {
    setFieldError(passInput, $("signup-password-error"), "");
  }
  if (!ok) {
    (emailInput.getAttribute("aria-invalid") ? emailInput : passInput).focus();
    return;
  }

  const btn = ui.signupForm.querySelector('button[type="submit"]');
  setBusy(btn, true);
  try {
    await sdk.createUserWithEmailAndPassword(auth, email, password);
    setMessage("Account created. You are signed in.", "ok");
  } catch (err) {
    setFormError($("signup-error"), authErrorText(err && err.code));
  } finally {
    setBusy(btn, false);
  }
}

async function handleGoogle() {
  setFormError($("signin-error"), "");
  setFormError($("signup-error"), "");
  setBusy(ui.googleButton, true);
  try {
    const provider = new sdk.GoogleAuthProvider();
    await sdk.signInWithPopup(auth, provider);
    setMessage("Signed in with Google.", "ok");
  } catch (err) {
    const code = err && err.code;
    if (code !== "auth/popup-closed-by-user" && code !== "auth/cancelled-popup-request") {
      setFormError(ui.signinForm.hidden ? $("signup-error") : $("signin-error"), authErrorText(code));
    }
  } finally {
    setBusy(ui.googleButton, false);
  }
}

async function handleForgotPassword() {
  const emailInput = $("signin-email");
  const email = emailInput.value.trim();
  if (!validEmail(email)) {
    setFieldError(emailInput, $("signin-email-error"), "Enter your email first, then tap Forgot password.");
    emailInput.focus();
    return;
  }
  setFieldError(emailInput, $("signin-email-error"), "");
  setFormError($("signin-error"), "");
  try {
    await sdk.sendPasswordResetEmail(auth, email);
    setMessage("If an account exists for " + email + ", a reset link is on its way. Check your spam folder too.", "ok");
  } catch (err) {
    setFormError($("signin-error"), authErrorText(err && err.code));
  }
}

async function handleSignOut() {
  setMessage("", "ok");
  try {
    await sdk.signOut(auth);
    setMessage("You are signed out.", "ok");
  } catch (err) {
    setMessage(authErrorText(err && err.code), "err");
  }
}

async function handleFeedback(ev) {
  ev.preventDefault();
  const user = auth.currentUser;
  const box = ui.feedbackMessage;
  const errorEl = $("feedback-message-error");
  const formError = $("feedback-error");
  const message = box.value.trim();

  setFormError(formError, "");
  if (message.length < MIN_MESSAGE) {
    setFieldError(box, errorEl, "Write at least " + MIN_MESSAGE + " characters so the note makes sense.");
    box.focus();
    return;
  }
  if (message.length > MAX_MESSAGE) {
    setFieldError(box, errorEl, "Keep it under " + MAX_MESSAGE + " characters.");
    box.focus();
    return;
  }
  setFieldError(box, errorEl, "");
  if (!user) {
    switchView("out");
    setMessage("Please sign in again to send feedback.", "err");
    return;
  }

  const topicInput = ui.feedbackForm.querySelector('input[name="topic"]:checked');
  const topic = topicInput ? topicInput.value : "other";
  const btn = ui.feedbackForm.querySelector('button[type="submit"]');
  setBusy(btn, true);
  try {
    await sdk.addDoc(sdk.collection(db, "feedback"), {
      uid: user.uid,
      email: user.email || "",
      topic: ["bug", "idea", "other"].includes(topic) ? topic : "other",
      message: message,
      createdAt: sdk.serverTimestamp(),
      page: (location.hostname || "site").slice(0, 40)
    });
    ui.feedbackForm.reset();
    document.querySelector('input[name="topic"][value="bug"]').checked = true;
    updateCounter();
    setMessage("Thanks. Your note is saved.", "ok");
  } catch (err) {
    setFormError(formError, firestoreErrorText(err && err.code));
  } finally {
    setBusy(btn, false);
  }
}

async function handleDeleteAccount() {
  const user = auth.currentUser;
  if (!user) return;
  setFormError(ui.deleteError, "");
  setBusy(ui.deleteConfirmButton, true);
  try {
    // Remove the notes this account sent, then remove the sign-in itself.
    const mine = await sdk.getDocs(sdk.query(sdk.collection(db, "feedback"), sdk.where("uid", "==", user.uid)));
    for (const docSnap of mine.docs) {
      await sdk.deleteDoc(docSnap.ref);
    }
    await sdk.deleteUser(user);
    setMessage("Your account and your feedback are deleted.", "ok");
  } catch (err) {
    const code = err && err.code;
    setFormError(ui.deleteError, authErrorText(code));
    if (code === "auth/requires-recent-login" || code === "auth/user-token-expired") {
      // Ask the user to sign in again before deleting the account.
      try { await sdk.signOut(auth); } catch (_) { /* ignore */ }
      switchView("out");
      setMessage("Sign in again, then tap Delete account within a few minutes to finish.", "err");
    }
  } finally {
    setBusy(ui.deleteConfirmButton, false);
  }
}

// ---------- Wiring ----------

function wire() {
  ui.tabSignin.addEventListener("click", () => selectTab("signin"));
  ui.tabSignup.addEventListener("click", () => selectTab("signup"));
  document.querySelectorAll("[data-switch-tab]").forEach((btn) => {
    btn.addEventListener("click", () => selectTab(btn.dataset.switchTab));
  });
  [ui.tabSignin, ui.tabSignup].forEach((tab) => {
    tab.addEventListener("keydown", (ev) => {
      if (ev.key !== "ArrowLeft" && ev.key !== "ArrowRight") return;
      ev.preventDefault();
      const next = tab === ui.tabSignin ? "signup" : "signin";
      selectTab(next);
      (next === "signin" ? ui.tabSignin : ui.tabSignup).focus();
    });
  });

  ui.signinForm.addEventListener("submit", handleSignIn);
  ui.signupForm.addEventListener("submit", handleSignUp);
  ui.googleButton.addEventListener("click", handleGoogle);
  $("forgot-password").addEventListener("click", handleForgotPassword);
  ui.signOut.addEventListener("click", handleSignOut);
  ui.feedbackForm.addEventListener("submit", handleFeedback);

  ui.feedbackMessage.addEventListener("input", () => {
    updateCounter();
    if (ui.feedbackMessage.getAttribute("aria-invalid") === "true") {
      setFieldError(ui.feedbackMessage, $("feedback-message-error"), "");
    }
  });
  $("signin-email").addEventListener("input", () => setFieldError($("signin-email"), $("signin-email-error"), ""));
  $("signin-password").addEventListener("input", () => setFieldError($("signin-password"), $("signin-password-error"), ""));
  $("signup-email").addEventListener("input", () => setFieldError($("signup-email"), $("signup-email-error"), ""));
  $("signup-password").addEventListener("input", () => setFieldError($("signup-password"), $("signup-password-error"), ""));

  ui.deleteOpen.addEventListener("click", () => {
    setFormError(ui.deleteError, "");
    show(ui.deleteConfirm, true);
    ui.deleteConfirmButton.focus();
  });
  ui.deleteCancel.addEventListener("click", () => {
    resetDeleteConfirm();
    ui.deleteOpen.focus();
  });
  ui.deleteConfirmButton.addEventListener("click", handleDeleteAccount);
}

async function boot() {
  if (!firebaseConfig || !firebaseConfig.apiKey) {
    showUnavailable();
    return;
  }
  try {
    const [appMod, authMod, fsMod] = await Promise.all([
      import(SDK + "firebase-app.js"),
      import(SDK + "firebase-auth.js"),
      import(SDK + "firebase-firestore.js")
    ]);
    sdk = Object.assign({}, appMod, authMod, fsMod);
    const app = sdk.initializeApp(firebaseConfig);
    auth = sdk.getAuth(app);
    db = sdk.getFirestore(app);
  } catch (err) {
    showUnavailable();
    return;
  }

  wire();
  updateCounter();

  // Success and error messages are set by the action that caused them, after
  // the Firebase call returns, so they never depend on callback order.
  sdk.onAuthStateChanged(auth, (user) => {
    resetDeleteConfirm();
    if (user) {
      ui.accountEmail.textContent = user.email || "your account";
      switchView("in");
    } else {
      switchView("out", "signin");
    }
  }, () => {
    showUnavailable();
  });
}

boot().catch(showUnavailable);
