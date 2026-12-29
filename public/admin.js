const firebaseConfig = {
  apiKey: "AIzaSyAyi8wSrfHPNiBAHhSZxw2GvOfZlebThzg",
  authDomain: "lockitall.firebaseapp.com",
  projectId: "lockitall",
  storageBucket: "lockitall.firebasestorage.app",
  messagingSenderId: "537534140568"
};
firebase.initializeApp(firebaseConfig);
const auth = firebase.auth();
const db = firebase.firestore();

const ADMIN_EMAIL = "kaflesaksham2@gmail.com";

const signinDiv = document.getElementById("signin");
const panel = document.getElementById("panel");
const authMsg = document.getElementById("authMsg");
const signoutBtn = document.getElementById("signoutBtn");
const refreshBtn = document.getElementById("refreshBtn");
const lastRefresh = document.getElementById("lastRefresh");

function isAdminUser(u) {
  return u && u.email === ADMIN_EMAIL && u.emailVerified;
}

function escape(s){ return String(s||"").replace(/[&<>]/g, c=>({"&":"&amp;","<":"&lt;",">":"&gt;"}[c])); }

async function load() {
  const installsSnap = await db.collection("installs").get();
  document.getElementById("phoneCount").textContent = installsSnap.size;
  const phonesTbody = document.getElementById("phones");
  phonesTbody.innerHTML = "";
  installsSnap.forEach(doc => {
    const d = doc.data();
    const tr = document.createElement("tr");
    tr.innerHTML = `<td>${escape(d.email)}</td><td>${escape(d.name)}</td><td>${escape(d.model)}</td><td>${d.android}</td><td>${escape(d.appVersion)}</td><td>${new Date(d.lastSeenAt).toLocaleString()}</td>`;
    phonesTbody.appendChild(tr);
  });

  const usersSnap = await db.collection("users").get();
  document.getElementById("userCount").textContent = usersSnap.size;
  const usersTbody = document.getElementById("users");
  usersTbody.innerHTML = "";
  const rows = await Promise.all(usersSnap.docs.map(async doc => {
    const d = doc.data();
    let habitCount = 0;
    let activeDays = 0;
    let bestStreak = 0;
    try {
      const log = await db.collection("users").doc(doc.id).collection("habitLog").limit(1500).get();
      habitCount = log.size;
      const dates = [...new Set(log.docs.map(x => x.data().date).filter(Boolean))].sort();
      activeDays = dates.length;
      let run = 0;
      let prev = null;
      for (const day of dates) {
        const t = new Date(day + "T00:00:00").getTime();
        run = prev !== null && t - prev === 86400000 ? run + 1 : 1;
        if (run > bestStreak) bestStreak = run;
        prev = t;
      }
    } catch (e) {}
    return `<tr><td>${escape(d.name || "")}</td><td>${escape(d.email || "")}</td><td>${escape(d.dob || "")}</td><td>${d.tokens || 0}</td><td>${habitCount}</td><td>${activeDays}</td><td>${bestStreak}</td></tr>`;
  }));
  usersTbody.innerHTML = rows.join("");

  lastRefresh.textContent = "Last loaded: " + new Date().toLocaleTimeString();
}

auth.onAuthStateChanged(async (u) => {
  if (!u) {
    signinDiv.classList.remove("hidden");
    panel.classList.add("hidden");
    signoutBtn.classList.add("hidden");
    return;
  }
  if (!isAdminUser(u)) {
    authMsg.textContent = "This account is not the admin.";
    authMsg.className = "err";
    await auth.signOut();
    signinDiv.classList.remove("hidden");
    panel.classList.add("hidden");
    signoutBtn.classList.add("hidden");
    return;
  }
  signinDiv.classList.add("hidden");
  panel.classList.remove("hidden");
  signoutBtn.classList.remove("hidden");
  authMsg.textContent = "";
  authMsg.className = "muted";
  try { await load(); } catch (e) { authMsg.textContent = "Read failed: " + e.message; authMsg.className = "err"; }
});

document.getElementById("emailBtn").onclick = async () => {
  authMsg.className = "muted";
  try {
    await auth.signInWithEmailAndPassword(document.getElementById("email").value, document.getElementById("pass").value);
  } catch (e) { authMsg.textContent = e.message; authMsg.className = "err"; }
};
document.getElementById("googleBtn").onclick = async () => {
  authMsg.className = "muted";
  try {
    await auth.signInWithPopup(new firebase.auth.GoogleAuthProvider());
  } catch (e) { authMsg.textContent = e.message; authMsg.className = "err"; }
};
signoutBtn.onclick = () => auth.signOut();
refreshBtn.onclick = async () => {
  try { await load(); } catch (e) { authMsg.textContent = "Read failed: " + e.message; authMsg.className = "err"; }
};