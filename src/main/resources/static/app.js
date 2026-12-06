const EMAIL_PATTERN = /^[a-z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-z0-9-]+(?:\.[a-z0-9-]+)+$/i;
const USERNAME_PATTERN = /^[a-z0-9_]{3,24}$/;

const state = {
  user: null,
  overview: { incoming: [], outgoing: [], friends: [] },
  activeSidebarTab: 'friends',
  activeFriendId: null,
  renderedMessageIds: new Set(),
  outgoingReceiptEls: new Map(),
  lastMessageId: 0,
  searchTimer: null,
  overviewTimer: null,
  messageTimer: null,
  feedbackTimer: null,
};

const elements = {
  body: document.body,
  brandTag: document.getElementById('brand-tag'),
  loadingView: document.getElementById('loading-view'),
  landingView: document.getElementById('landing-view'),
  welcomeView: document.getElementById('welcome-view'),
  workspaceView: document.getElementById('workspace-view'),
  workspaceShell: document.getElementById('workspace-shell'),
  guestNav: document.getElementById('guest-nav'),
  userNav: document.getElementById('user-nav'),
  headerUserName: document.getElementById('header-user-name'),
  headerProfileBtn: document.getElementById('header-profile-btn'),
  headerUserHandle: document.getElementById('header-user-handle'),
  navLoginBtn: document.getElementById('nav-login-btn'),
  navRegisterBtn: document.getElementById('nav-register-btn'),
  headerLogoutBtn: document.getElementById('header-logout-btn'),
  logoutButton: document.getElementById('logout-button'),
  tabRegister: document.getElementById('tab-register'),
  tabLogin: document.getElementById('tab-login'),
  panelRegister: document.getElementById('panel-register'),
  panelLogin: document.getElementById('panel-login'),
  switchToLogin: document.getElementById('switch-to-login'),
  switchToRegister: document.getElementById('switch-to-register'),
  registerForm: document.getElementById('register-form'),
  loginForm: document.getElementById('login-form'),
  usernameForm: document.getElementById('username-form'),
  registerAlert: document.getElementById('register-alert'),
  loginAlert: document.getElementById('login-alert'),
  usernameAlert: document.getElementById('username-alert'),
  registerSubmit: document.getElementById('register-submit'),
  loginSubmit: document.getElementById('login-submit'),
  usernameSubmit: document.getElementById('username-submit'),
  regFirstName: document.getElementById('reg-first-name'),
  regLastName: document.getElementById('reg-last-name'),
  regEmail: document.getElementById('reg-email'),
  regPassword: document.getElementById('reg-password'),
  loginEmail: document.getElementById('login-email'),
  loginPassword: document.getElementById('login-password'),
  setupUsername: document.getElementById('setup-username'),
  strengthBars: document.getElementById('strength-bars'),
  strengthLabel: document.getElementById('strength-label'),
  welcomeGreeting: document.getElementById('welcome-greeting'),
  welcomeSubtitle: document.getElementById('welcome-subtitle'),
  metaFullName: document.getElementById('meta-full-name'),
  metaEmail: document.getElementById('meta-email'),
  metaCreatedAt: document.getElementById('meta-created-at'),
  workspaceGreeting: document.getElementById('workspace-greeting'),
  workspaceHandle: document.getElementById('workspace-handle'),
  friendSearchInput: document.getElementById('friend-search-input'),
  friendSearchClear: document.getElementById('friend-search-clear'),
  searchResultsBox: document.getElementById('search-results-box'),
  searchResultsList: document.getElementById('search-results-list'),
  workspaceFeedback: document.getElementById('workspace-feedback'),
  tabFriends: document.getElementById('tab-friends'),
  tabRequests: document.getElementById('tab-requests'),
  panelFriends: document.getElementById('panel-friends'),
  panelRequests: document.getElementById('panel-requests'),
  friendsCount: document.getElementById('friends-count'),
  requestsBadge: document.getElementById('requests-badge'),
  friendsList: document.getElementById('friends-list'),
  friendsEmpty: document.getElementById('friends-empty'),
  incomingRequestsList: document.getElementById('incoming-requests-list'),
  incomingEmpty: document.getElementById('incoming-empty'),
  outgoingRequestsList: document.getElementById('outgoing-requests-list'),
  outgoingEmpty: document.getElementById('outgoing-empty'),
  chatEmptyState: document.getElementById('chat-empty-state'),
  chatActive: document.getElementById('chat-active'),
  chatBackBtn: document.getElementById('chat-back-btn'),
  chatPeerAvatar: document.getElementById('chat-peer-avatar'),
  chatPeerName: document.getElementById('chat-peer-name'),
  chatPeerHandle: document.getElementById('chat-peer-handle'),
  chatMessages: document.getElementById('chat-messages'),
  chatComposeForm: document.getElementById('chat-compose-form'),
  chatInput: document.getElementById('chat-input'),
  chatSendBtn: document.getElementById('chat-send-btn'),
  profileModal: document.getElementById('profile-modal'),
  profileCloseBtn: document.getElementById('profile-close-btn'),
  profileCancelBtn: document.getElementById('profile-cancel-btn'),
  profileSaveBtn: document.getElementById('profile-save-btn'),
  profileForm: document.getElementById('profile-form'),
  profileAlert: document.getElementById('profile-alert'),
  profileFirstName: document.getElementById('profile-first-name'),
  profileLastName: document.getElementById('profile-last-name'),
  profileUsername: document.getElementById('profile-username'),
  profileEmail: document.getElementById('profile-email'),
};

const registerFieldMap = {
  firstName: { input: elements.regFirstName, err: document.getElementById('err-reg-first-name') },
  lastName: { input: elements.regLastName, err: document.getElementById('err-reg-last-name') },
  email: { input: elements.regEmail, err: document.getElementById('err-reg-email') },
  password: { input: elements.regPassword, err: document.getElementById('err-reg-password') },
};

const loginFieldMap = {
  email: { input: elements.loginEmail, err: document.getElementById('err-login-email') },
  password: { input: elements.loginPassword, err: document.getElementById('err-login-password') },
};

const usernameFieldMap = {
  username: { input: elements.setupUsername, err: document.getElementById('err-setup-username') },
};

const profileFieldMap = {
  firstName: {
    input: elements.profileFirstName,
    err: document.getElementById('err-profile-first-name'),
  },
  lastName: {
    input: elements.profileLastName,
    err: document.getElementById('err-profile-last-name'),
  },
  username: {
    input: elements.profileUsername,
    err: document.getElementById('err-profile-username'),
  },
  email: {
    input: elements.profileEmail,
    err: document.getElementById('err-profile-email'),
  },
};

function clearFormFeedback(fieldMap, alertEl) {
  alertEl.hidden = true;
  alertEl.textContent = '';
  for (const { input, err } of Object.values(fieldMap)) {
    input.classList.remove('is-invalid');
    input.removeAttribute('aria-invalid');
    err.textContent = '';
  }
}

function applyFieldErrors(fieldMap, errors = {}) {
  for (const [key, message] of Object.entries(errors)) {
    const entry = fieldMap[key];
    if (!entry || !message) continue;
    entry.input.classList.add('is-invalid');
    entry.input.setAttribute('aria-invalid', 'true');
    entry.err.textContent = message;
  }
}

function showAlert(alertEl, message) {
  alertEl.textContent = message;
  alertEl.hidden = false;
}

function showWorkspaceFeedback(message) {
  clearTimeout(state.feedbackTimer);
  elements.workspaceFeedback.textContent = message;
  elements.workspaceFeedback.hidden = false;
  state.feedbackTimer = setTimeout(() => {
    elements.workspaceFeedback.hidden = true;
    elements.workspaceFeedback.textContent = '';
  }, 4000);
}

function setAuthMode(mode, { focusField = false } = {}) {
  const isRegister = mode === 'register';

  elements.tabRegister.classList.toggle('is-active', isRegister);
  elements.tabRegister.setAttribute('aria-selected', String(isRegister));
  elements.panelRegister.hidden = !isRegister;

  elements.tabLogin.classList.toggle('is-active', !isRegister);
  elements.tabLogin.setAttribute('aria-selected', String(!isRegister));
  elements.panelLogin.hidden = isRegister;

  if (isRegister) {
    clearFormFeedback(loginFieldMap, elements.loginAlert);
    if (focusField) elements.regFirstName.focus();
  } else {
    clearFormFeedback(registerFieldMap, elements.registerAlert);
    if (focusField) elements.loginEmail.focus();
  }
}

function setSidebarTab(tab) {
  const isFriends = tab === 'friends';
  state.activeSidebarTab = tab;

  elements.tabFriends.classList.toggle('is-active', isFriends);
  elements.tabFriends.setAttribute('aria-selected', String(isFriends));
  elements.panelFriends.hidden = !isFriends;

  elements.tabRequests.classList.toggle('is-active', !isFriends);
  elements.tabRequests.setAttribute('aria-selected', String(!isFriends));
  elements.panelRequests.hidden = isFriends;
}

function stopPolling() {
  clearInterval(state.overviewTimer);
  clearInterval(state.messageTimer);
  clearTimeout(state.searchTimer);
  state.overviewTimer = null;
  state.messageTimer = null;
  state.searchTimer = null;
}

function showLoadingState() {
  stopPolling();
  elements.body.dataset.authState = 'loading';
  elements.loadingView.hidden = false;
  elements.landingView.hidden = true;
  elements.welcomeView.hidden = true;
  elements.workspaceView.hidden = true;
}

function showGuestState() {
  stopPolling();
  state.user = null;
  state.overview = { incoming: [], outgoing: [], friends: [] };
  state.activeFriendId = null;
  state.renderedMessageIds.clear();
  state.outgoingReceiptEls.clear();
  state.lastMessageId = 0;

  elements.body.dataset.authState = 'guest';
  elements.brandTag.textContent = 'WEB APP';
  elements.loadingView.hidden = true;
  elements.landingView.hidden = false;
  elements.welcomeView.hidden = true;
  elements.workspaceView.hidden = true;
  elements.guestNav.hidden = false;
  elements.userNav.hidden = true;
  elements.headerUserName.hidden = false;
  elements.headerProfileBtn.hidden = true;
  elements.profileModal.hidden = true;
}

function formatCreatedAt(isoString) {
  if (!isoString) return 'Just now';
  const parsed = new Date(isoString);
  if (Number.isNaN(parsed.getTime())) return 'Just now';
  return parsed.toLocaleDateString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  });
}

function formatShortTime(isoString) {
  if (!isoString) return '';
  const parsed = new Date(isoString);
  if (Number.isNaN(parsed.getTime())) return '';
  return parsed.toLocaleTimeString(undefined, { hour: '2-digit', minute: '2-digit' });
}

function getInitials(firstName = '', lastName = '') {
  const a = firstName.trim().charAt(0).toUpperCase();
  const b = lastName.trim().charAt(0).toUpperCase();
  return (a + b) || '?';
}

function showAuthenticatedState(user, subtitleText) {
  state.user = user;
  const displayName = user.fullName || `${user.firstName} ${user.lastName}`.trim();

  elements.body.dataset.authState = 'authenticated';
  elements.loadingView.hidden = true;
  elements.landingView.hidden = true;
  elements.guestNav.hidden = true;
  elements.userNav.hidden = false;

  if (!user.username) {
    stopPolling();
    elements.brandTag.textContent = 'ONBOARDING';
    elements.headerUserName.textContent = `Hi, ${displayName}`;
    elements.headerUserName.hidden = false;
    elements.headerProfileBtn.hidden = true;
    elements.profileModal.hidden = true;
    elements.workspaceView.hidden = true;
    elements.welcomeView.hidden = false;

    elements.welcomeGreeting.textContent = `Hi, ${displayName}`;
    elements.welcomeSubtitle.textContent =
      subtitleText || 'Choose your unique username to search friends and start chatting.';
    elements.metaFullName.textContent = displayName;
    elements.metaEmail.textContent = user.email;
    elements.metaCreatedAt.textContent = formatCreatedAt(user.createdAt);
    clearFormFeedback(usernameFieldMap, elements.usernameAlert);
    elements.setupUsername.focus();
    return;
  }

  elements.brandTag.textContent = 'CHAT';
  elements.welcomeView.hidden = true;
  elements.workspaceView.hidden = false;
  // First-time setup is complete: hide the "Hi, {username}" capsule and show the @{username} profile button.
  elements.headerUserName.hidden = true;
  elements.headerUserName.textContent = '';
  elements.headerUserHandle.textContent = `@${user.username}`;
  elements.headerProfileBtn.hidden = false;
  elements.workspaceGreeting.textContent = displayName;
  elements.workspaceHandle.textContent = `@${user.username}`;

  startWorkspacePolling();
}

function evaluatePasswordStrength(password) {
  if (!password) return { level: 0, label: 'Min 8 characters' };
  let score = 0;
  if (password.length >= 8) score += 1;
  if (password.length >= 12) score += 1;
  if (/[a-z]/.test(password) && /[A-Z]/.test(password)) score += 1;
  if (/\d/.test(password) || /[^a-zA-Z0-9]/.test(password)) score += 1;

  if (password.length < 8) return { level: 1, label: 'Too short' };
  const labels = ['Min 8 characters', 'Weak', 'Fair', 'Good', 'Strong'];
  return { level: score, label: labels[score] || 'Strong' };
}

function updateStrengthMeter() {
  const { level, label } = evaluatePasswordStrength(elements.regPassword.value);
  elements.strengthBars.dataset.level = String(level);
  elements.strengthLabel.textContent = label;
}

function validateRegisterClient(values) {
  const errors = {};
  if (!values.firstName.trim()) errors.firstName = 'First name is required.';
  if (!values.lastName.trim()) errors.lastName = 'Last name is required.';

  const email = values.email.trim();
  if (!email) errors.email = 'Email ID is required.';
  else if (!EMAIL_PATTERN.test(email)) errors.email = 'Enter a valid email address.';

  if (!values.password) errors.password = 'Password is required.';
  else if (values.password.length < 8) {
    errors.password = 'Password must be at least 8 characters.';
  }
  return errors;
}

function validateLoginClient(values) {
  const errors = {};
  const email = values.email.trim();
  if (!email) errors.email = 'Email ID is required.';
  else if (!EMAIL_PATTERN.test(email)) errors.email = 'Enter a valid email address.';

  if (!values.password) errors.password = 'Password is required.';
  return errors;
}

function normalizeUsernameInput(raw) {
  return raw.trim().replace(/^@+/, '').toLowerCase();
}

async function apiRequest(url, options = {}) {
  const response = await fetch(url, {
    credentials: 'same-origin',
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {}),
    },
    ...options,
  });

  let data = null;
  try {
    data = await response.json();
  } catch {
    data = null;
  }
  return { ok: response.ok, status: response.status, data };
}

function setSubmitting(button, isSubmitting, idleLabel, busyLabel) {
  button.disabled = isSubmitting;
  button.textContent = isSubmitting ? busyLabel : idleLabel;
}

function wirePasswordToggles() {
  const buttons = document.querySelectorAll('.password-toggle');
  for (const btn of buttons) {
    btn.addEventListener('click', () => {
      const targetId = btn.getAttribute('data-toggle-for');
      const input = document.getElementById(targetId);
      if (!input) return;
      const reveal = input.type === 'password';
      input.type = reveal ? 'text' : 'password';
      btn.setAttribute('aria-pressed', String(reveal));
      btn.setAttribute('aria-label', reveal ? 'Hide password' : 'Show password');
    });
  }
}

function wireClearOnInput(fieldMap, alertEl) {
  for (const { input, err } of Object.values(fieldMap)) {
    input.addEventListener('input', () => {
      if (input.classList.contains('is-invalid')) {
        input.classList.remove('is-invalid');
        input.removeAttribute('aria-invalid');
        err.textContent = '';
      }
      if (!alertEl.hidden) {
        alertEl.hidden = true;
        alertEl.textContent = '';
      }
    });
  }
}

async function handleRegisterSubmit(event) {
  event.preventDefault();
  clearFormFeedback(registerFieldMap, elements.registerAlert);

  const payload = {
    firstName: elements.regFirstName.value,
    lastName: elements.regLastName.value,
    email: elements.regEmail.value,
    password: elements.regPassword.value,
  };

  const clientErrors = validateRegisterClient(payload);
  if (Object.keys(clientErrors).length > 0) {
    applyFieldErrors(registerFieldMap, clientErrors);
    const firstInvalidKey = Object.keys(clientErrors)[0];
    registerFieldMap[firstInvalidKey]?.input.focus();
    return;
  }

  setSubmitting(elements.registerSubmit, true, 'Create account', 'Creating account…');
  try {
    const { ok, data } = await apiRequest('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
    });

    if (!ok) {
      if (data?.errors) applyFieldErrors(registerFieldMap, data.errors);
      showAlert(elements.registerAlert, data?.error || 'Could not create your account.');
      return;
    }

    elements.registerForm.reset();
    updateStrengthMeter();
    showAuthenticatedState(
      data.user,
      'Account created. Choose your unique username to search friends and start chatting.'
    );
  } catch {
    showAlert(elements.registerAlert, 'Network error. Please try again.');
  } finally {
    setSubmitting(elements.registerSubmit, false, 'Create account', 'Creating account…');
  }
}

async function handleLoginSubmit(event) {
  event.preventDefault();
  clearFormFeedback(loginFieldMap, elements.loginAlert);

  const payload = {
    email: elements.loginEmail.value,
    password: elements.loginPassword.value,
  };

  const clientErrors = validateLoginClient(payload);
  if (Object.keys(clientErrors).length > 0) {
    applyFieldErrors(loginFieldMap, clientErrors);
    const firstInvalidKey = Object.keys(clientErrors)[0];
    loginFieldMap[firstInvalidKey]?.input.focus();
    return;
  }

  setSubmitting(elements.loginSubmit, true, 'Log in', 'Logging in…');
  try {
    const { ok, data } = await apiRequest('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
    });

    if (!ok) {
      if (data?.errors) applyFieldErrors(loginFieldMap, data.errors);
      showAlert(elements.loginAlert, data?.error || 'Invalid email ID or password.');
      return;
    }

    elements.loginForm.reset();
    showAuthenticatedState(data.user);
  } catch {
    showAlert(elements.loginAlert, 'Network error. Please try again.');
  } finally {
    setSubmitting(elements.loginSubmit, false, 'Log in', 'Logging in…');
  }
}

async function handleUsernameSubmit(event) {
  event.preventDefault();
  clearFormFeedback(usernameFieldMap, elements.usernameAlert);

  const normalized = normalizeUsernameInput(elements.setupUsername.value);
  if (!normalized) {
    applyFieldErrors(usernameFieldMap, { username: 'Username is required.' });
    elements.setupUsername.focus();
    return;
  }
  if (!USERNAME_PATTERN.test(normalized)) {
    applyFieldErrors(usernameFieldMap, {
      username: 'Username must be 3–24 characters using letters, numbers, or underscores.',
    });
    elements.setupUsername.focus();
    return;
  }

  setSubmitting(elements.usernameSubmit, true, 'Save username', 'Saving…');
  try {
    const { ok, status, data } = await apiRequest('/api/users/username', {
      method: 'POST',
      body: JSON.stringify({ username: normalized }),
    });

    if (status === 401) {
      showGuestState();
      return;
    }

    if (!ok) {
      if (data?.errors) applyFieldErrors(usernameFieldMap, data.errors);
      showAlert(elements.usernameAlert, data?.error || 'Could not save username.');
      return;
    }

    elements.usernameForm.reset();
    showAuthenticatedState(data.user);
  } catch {
    showAlert(elements.usernameAlert, 'Network error. Please try again.');
  } finally {
    setSubmitting(elements.usernameSubmit, false, 'Save username', 'Saving…');
  }
}

function openProfileModal() {
  if (!state.user) return;
  clearFormFeedback(profileFieldMap, elements.profileAlert);
  elements.profileFirstName.value = state.user.firstName || '';
  elements.profileLastName.value = state.user.lastName || '';
  elements.profileUsername.value = state.user.username || '';
  elements.profileEmail.value = state.user.email || '';
  elements.profileModal.hidden = false;
  elements.profileFirstName.focus();
}

function closeProfileModal() {
  elements.profileModal.hidden = true;
  clearFormFeedback(profileFieldMap, elements.profileAlert);
}

function validateProfileClient(values) {
  const errors = {};
  if (!values.firstName.trim()) errors.firstName = 'First name is required.';
  if (!values.lastName.trim()) errors.lastName = 'Last name is required.';

  const username = normalizeUsernameInput(values.username);
  if (!username) errors.username = 'Username is required.';
  else if (!USERNAME_PATTERN.test(username)) {
    errors.username = 'Username must be 3–24 characters using letters, numbers, or underscores.';
  }

  const email = values.email.trim();
  if (!email) errors.email = 'Email ID is required.';
  else if (!EMAIL_PATTERN.test(email)) errors.email = 'Enter a valid email address.';

  return errors;
}

async function handleProfileSubmit(event) {
  event.preventDefault();
  clearFormFeedback(profileFieldMap, elements.profileAlert);

  const payload = {
    firstName: elements.profileFirstName.value,
    lastName: elements.profileLastName.value,
    username: normalizeUsernameInput(elements.profileUsername.value),
    email: elements.profileEmail.value,
  };

  const clientErrors = validateProfileClient(payload);
  if (Object.keys(clientErrors).length > 0) {
    applyFieldErrors(profileFieldMap, clientErrors);
    const firstInvalidKey = Object.keys(clientErrors)[0];
    profileFieldMap[firstInvalidKey]?.input.focus();
    return;
  }

  setSubmitting(elements.profileSaveBtn, true, 'Save changes', 'Saving…');
  try {
    const { ok, status, data } = await apiRequest('/api/users/profile', {
      method: 'PUT',
      body: JSON.stringify(payload),
    });

    if (status === 401) {
      closeProfileModal();
      showGuestState();
      return;
    }

    if (!ok) {
      if (data?.errors) applyFieldErrors(profileFieldMap, data.errors);
      showAlert(elements.profileAlert, data?.error || 'Could not update your profile.');
      return;
    }

    closeProfileModal();
    showAuthenticatedState(data.user);
    showWorkspaceFeedback('Profile updated.');
  } catch {
    showAlert(elements.profileAlert, 'Network error. Please try again.');
  } finally {
    setSubmitting(elements.profileSaveBtn, false, 'Save changes', 'Saving…');
  }
}

async function handleLogout() {
  stopPolling();
  elements.logoutButton.disabled = true;
  elements.headerLogoutBtn.disabled = true;
  try {
    await apiRequest('/api/auth/logout', { method: 'POST' });
  } finally {
    elements.logoutButton.disabled = false;
    elements.headerLogoutBtn.disabled = false;
    elements.friendSearchInput.value = '';
    elements.friendSearchClear.hidden = true;
    elements.searchResultsBox.hidden = true;
    elements.chatActive.hidden = true;
    elements.chatEmptyState.hidden = false;
    elements.workspaceShell.classList.remove('has-active-chat');
    setAuthMode('login');
    showGuestState();
  }
}

function createActionBtn(label, variantClass, onClick) {
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.className = `btn ${variantClass} btn-xs`;
  btn.textContent = label;
  btn.addEventListener('click', onClick);
  return btn;
}

function createPersonRow(person, actionButtons) {
  const row = document.createElement('div');
  row.className = 'person-row';

  const info = document.createElement('div');
  info.className = 'person-info';

  const name = document.createElement('p');
  name.className = 'person-name';
  name.textContent = person.fullName;

  const handle = document.createElement('p');
  handle.className = 'person-handle';
  handle.textContent = `@${person.username}`;

  info.append(name, handle);

  const actions = document.createElement('div');
  actions.className = 'person-actions';
  for (const el of actionButtons) {
    actions.appendChild(el);
  }

  row.append(info, actions);
  return row;
}

function renderSearchResults(results) {
  const query = normalizeUsernameInput(elements.friendSearchInput.value);
  elements.searchResultsList.textContent = '';

  if (!query) {
    elements.searchResultsBox.hidden = true;
    return;
  }

  elements.searchResultsBox.hidden = false;
  if (results.length === 0) {
    const empty = document.createElement('p');
    empty.className = 'empty-line';
    empty.textContent = `No user found matching @${query}.`;
    elements.searchResultsList.appendChild(empty);
    return;
  }

  for (const person of results) {
    const buttons = [];
    if (person.relationshipStatus === 'NONE') {
      buttons.push(
        createActionBtn('Send request', 'btn-primary', () => sendFriendRequest(person.username))
      );
    } else if (person.relationshipStatus === 'OUTGOING_PENDING') {
      const tag = document.createElement('span');
      tag.className = 'muted-tag';
      tag.textContent = 'Sent';
      buttons.push(tag);
      buttons.push(
        createActionBtn('Cancel', 'btn-outline', () => cancelFriendRequest(person.requestId))
      );
    } else if (person.relationshipStatus === 'INCOMING_PENDING') {
      buttons.push(
        createActionBtn('Accept', 'btn-primary', () =>
          respondToRequest(person.requestId, 'accept', person)
        )
      );
      buttons.push(
        createActionBtn('Decline', 'btn-outline', () =>
          respondToRequest(person.requestId, 'decline')
        )
      );
    } else if (person.relationshipStatus === 'ACCEPTED') {
      buttons.push(
        createActionBtn('Chat', 'btn-outline', () => {
          clearSearch();
          openChatWithFriend(person);
        })
      );
    }

    elements.searchResultsList.appendChild(createPersonRow(person, buttons));
  }
}

function renderOverview() {
  const { incoming = [], outgoing = [], friends = [] } = state.overview;

  elements.friendsCount.textContent = String(friends.length);
  if (incoming.length > 0) {
    elements.requestsBadge.textContent = String(incoming.length);
    elements.requestsBadge.hidden = false;
  } else {
    elements.requestsBadge.hidden = true;
  }

  // Friends list
  elements.friendsList.textContent = '';
  elements.friendsEmpty.hidden = friends.length > 0;
  for (const item of friends) {
    const friend = item.friend;
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = `friend-item${state.activeFriendId === friend.id ? ' is-selected' : ''}`;
    btn.addEventListener('click', () => openChatWithFriend(friend));

    const avatar = document.createElement('div');
    avatar.className = 'avatar-circle';
    avatar.textContent = getInitials(friend.firstName, friend.lastName);

    const meta = document.createElement('div');
    meta.className = 'friend-meta';

    const top = document.createElement('div');
    top.className = 'friend-top';

    const name = document.createElement('span');
    name.className = 'friend-name';
    name.textContent = friend.fullName;

    const time = document.createElement('span');
    time.className = 'friend-time';
    time.textContent = formatShortTime(item.lastMessageAt || item.connectedAt);

    top.append(name, time);

    const preview = document.createElement('p');
    preview.className = 'friend-preview';
    if (item.lastMessage && item.lastMessageSenderId === state.user?.id && item.lastMessageStatus) {
      const receipt = createReceiptSpan(item.lastMessageStatus);
      preview.appendChild(receipt);
    }
    const previewText = document.createElement('span');
    previewText.className = 'friend-preview-text';
    previewText.textContent = item.lastMessage
      ? `@${friend.username} · ${item.lastMessage}`
      : `@${friend.username} · Tap to start chatting`;
    preview.appendChild(previewText);

    meta.append(top, preview);
    btn.append(avatar, meta);
    elements.friendsList.appendChild(btn);
  }

  // Incoming requests
  elements.incomingRequestsList.textContent = '';
  elements.incomingEmpty.hidden = incoming.length > 0;
  for (const req of incoming) {
    const row = createPersonRow(req.user, [
      createActionBtn('Accept', 'btn-primary', () =>
        respondToRequest(req.id, 'accept', req.user)
      ),
      createActionBtn('Decline', 'btn-outline', () => respondToRequest(req.id, 'decline')),
    ]);
    elements.incomingRequestsList.appendChild(row);
  }

  // Outgoing requests
  elements.outgoingRequestsList.textContent = '';
  elements.outgoingEmpty.hidden = outgoing.length > 0;
  for (const req of outgoing) {
    const tag = document.createElement('span');
    tag.className = 'muted-tag';
    tag.textContent = 'Pending';
    const row = createPersonRow(req.user, [
      tag,
      createActionBtn('Cancel', 'btn-outline', () => cancelFriendRequest(req.id)),
    ]);
    elements.outgoingRequestsList.appendChild(row);
  }
}

async function loadOverview() {
  if (!state.user?.username) return;
  const { ok, status, data } = await apiRequest('/api/friends/requests', { method: 'GET' });
  if (status === 401) {
    showGuestState();
    return;
  }
  if (!ok || !data) return;
  state.overview = data;
  renderOverview();
}

async function performSearch() {
  const query = normalizeUsernameInput(elements.friendSearchInput.value);
  elements.friendSearchClear.hidden = elements.friendSearchInput.value.length === 0;
  if (!query) {
    elements.searchResultsBox.hidden = true;
    elements.searchResultsList.textContent = '';
    return;
  }

  const { ok, status, data } = await apiRequest(
    `/api/users/search?q=${encodeURIComponent(query)}`,
    { method: 'GET' }
  );
  if (status === 401) {
    showGuestState();
    return;
  }
  if (!ok || !data) return;
  renderSearchResults(data.users || []);
}

function clearSearch() {
  elements.friendSearchInput.value = '';
  elements.friendSearchClear.hidden = true;
  elements.searchResultsBox.hidden = true;
  elements.searchResultsList.textContent = '';
}

async function sendFriendRequest(username) {
  const { ok, data } = await apiRequest('/api/friends/requests', {
    method: 'POST',
    body: JSON.stringify({ username }),
  });

  if (!ok) {
    showWorkspaceFeedback(data?.error || 'Could not send chat request.');
    return;
  }

  if (data?.request?.status === 'ACCEPTED') {
    showWorkspaceFeedback(`Connected with @${username}. You can chat now.`);
  } else {
    showWorkspaceFeedback(`Chat request sent to @${username}.`);
  }

  await Promise.all([loadOverview(), performSearch()]);
}

async function respondToRequest(requestId, action, acceptedFriend = null) {
  const { ok, data } = await apiRequest(`/api/friends/requests/${requestId}/${action}`, {
    method: 'POST',
  });

  if (!ok) {
    showWorkspaceFeedback(data?.error || `Could not ${action} request.`);
    return;
  }

  await Promise.all([loadOverview(), performSearch()]);
  if (action === 'accept' && acceptedFriend) {
    showWorkspaceFeedback(`Accepted @${acceptedFriend.username}. You can chat now.`);
    setSidebarTab('friends');
    openChatWithFriend(acceptedFriend);
  }
}

async function cancelFriendRequest(requestId) {
  const { ok, data } = await apiRequest(`/api/friends/requests/${requestId}`, {
    method: 'DELETE',
  });
  if (!ok) {
    showWorkspaceFeedback(data?.error || 'Could not cancel request.');
    return;
  }
  await Promise.all([loadOverview(), performSearch()]);
}

function applyReceiptState(el, status) {
  if (status === 'READ') {
    el.textContent = '>>';
    el.classList.add('is-read');
    el.title = 'Read';
    el.setAttribute('aria-label', 'Read');
  } else if (status === 'DELIVERED') {
    el.textContent = '>>';
    el.classList.remove('is-read');
    el.title = 'Delivered';
    el.setAttribute('aria-label', 'Delivered');
  } else {
    el.textContent = '>';
    el.classList.remove('is-read');
    el.title = 'Sent';
    el.setAttribute('aria-label', 'Sent');
  }
}

function createReceiptSpan(status) {
  const receipt = document.createElement('span');
  receipt.className = 'msg-receipt';
  applyReceiptState(receipt, status);
  return receipt;
}

function syncOutgoingReceipts(deliveredUpToId = 0, readUpToId = 0) {
  for (const [messageId, receiptEl] of state.outgoingReceiptEls.entries()) {
    if (messageId <= readUpToId) {
      applyReceiptState(receiptEl, 'READ');
    } else if (messageId <= deliveredUpToId) {
      applyReceiptState(receiptEl, 'DELIVERED');
    } else {
      applyReceiptState(receiptEl, 'SENT');
    }
  }
}

function appendMessageElement(msg) {
  if (state.renderedMessageIds.has(msg.id)) return false;
  state.renderedMessageIds.add(msg.id);
  if (msg.id > state.lastMessageId) state.lastMessageId = msg.id;

  const emptyBanner = elements.chatMessages.querySelector('.chat-day-empty');
  if (emptyBanner) emptyBanner.remove();

  const isMine = msg.senderId === state.user?.id;
  const row = document.createElement('div');
  row.className = `msg-row ${isMine ? 'is-mine' : 'is-theirs'}`;

  const bubble = document.createElement('div');
  bubble.className = 'msg-bubble';
  bubble.textContent = msg.content;

  const metaRow = document.createElement('div');
  metaRow.className = 'msg-meta-row';

  const time = document.createElement('span');
  time.className = 'msg-time';
  time.textContent = formatShortTime(msg.createdAt);
  metaRow.appendChild(time);

  if (isMine) {
    const receipt = createReceiptSpan(msg.status || 'SENT');
    state.outgoingReceiptEls.set(msg.id, receipt);
    metaRow.appendChild(receipt);
  }

  row.append(bubble, metaRow);
  elements.chatMessages.appendChild(row);
  return true;
}

function isNearBottom(container) {
  return container.scrollHeight - container.scrollTop - container.clientHeight < 90;
}

function scrollChatToBottom() {
  elements.chatMessages.scrollTop = elements.chatMessages.scrollHeight;
}

async function markConversationRead(friendId, upToId = null) {
  if (!friendId || state.activeFriendId !== friendId) return;
  if (document.visibilityState !== 'visible') return;
  try {
    await apiRequest(`/api/chats/${friendId}/read`, {
      method: 'POST',
      body: JSON.stringify(upToId ? { upToId } : {}),
    });
  } catch {
    // Ignore transient network failures; next poll retries automatically.
  }
}

async function loadMessages(friendId, { incremental = false } = {}) {
  if (!friendId || state.activeFriendId !== friendId) return;

  const query =
    incremental && state.lastMessageId > 0 ? `?afterId=${state.lastMessageId}` : '';
  const { ok, status, data } = await apiRequest(
    `/api/chats/${friendId}/messages${query}`,
    { method: 'GET' }
  );

  if (status === 401) {
    showGuestState();
    return;
  }
  if (state.activeFriendId !== friendId) return;
  if (!ok || !data) return;

  const messages = data.messages || [];
  const shouldScroll = !incremental || isNearBottom(elements.chatMessages);

  if (!incremental) {
    elements.chatMessages.textContent = '';
    state.renderedMessageIds.clear();
    state.outgoingReceiptEls.clear();
    state.lastMessageId = 0;

    if (messages.length === 0) {
      const empty = document.createElement('p');
      empty.className = 'chat-day-empty';
      empty.textContent = 'You are connected. Send the first message below.';
      elements.chatMessages.appendChild(empty);
      return;
    }
  }

  let added = false;
  let newestIncomingUnreadId = 0;
  for (const msg of messages) {
    if (appendMessageElement(msg)) added = true;
    if (msg.senderId !== state.user?.id && !msg.readAt && msg.id > newestIncomingUnreadId) {
      newestIncomingUnreadId = msg.id;
    }
  }

  syncOutgoingReceipts(data.deliveredUpToId || 0, data.readUpToId || 0);

  if (added && shouldScroll) {
    scrollChatToBottom();
  }

  if (newestIncomingUnreadId > 0 && document.visibilityState === 'visible') {
    await markConversationRead(friendId, newestIncomingUnreadId);
  }
}

function openChatWithFriend(friend) {
  state.activeFriendId = friend.id;
  state.renderedMessageIds.clear();
  state.outgoingReceiptEls.clear();
  state.lastMessageId = 0;

  elements.chatEmptyState.hidden = true;
  elements.chatActive.hidden = false;
  elements.workspaceShell.classList.add('has-active-chat');

  elements.chatPeerAvatar.textContent = getInitials(friend.firstName, friend.lastName);
  elements.chatPeerName.textContent = friend.fullName;
  elements.chatPeerHandle.textContent = `@${friend.username}`;
  elements.chatInput.placeholder = `Message @${friend.username}…`;

  renderOverview();
  loadMessages(friend.id, { incremental: false });
  startMessagePolling();
  elements.chatInput.focus();
}

function closeActiveChatMobile() {
  state.activeFriendId = null;
  clearInterval(state.messageTimer);
  state.messageTimer = null;
  elements.workspaceShell.classList.remove('has-active-chat');
  renderOverview();
}

async function handleSendMessage(event) {
  event.preventDefault();
  const friendId = state.activeFriendId;
  const content = elements.chatInput.value.trim();
  if (!friendId || !content) return;

  elements.chatSendBtn.disabled = true;
  try {
    const { ok, status, data } = await apiRequest(`/api/chats/${friendId}/messages`, {
      method: 'POST',
      body: JSON.stringify({ content }),
    });

    if (status === 401) {
      showGuestState();
      return;
    }
    if (!ok || !data?.message) {
      showWorkspaceFeedback(data?.error || 'Could not send message.');
      return;
    }

    elements.chatInput.value = '';
    if (state.activeFriendId === friendId) {
      appendMessageElement(data.message);
      scrollChatToBottom();
    }
    loadOverview();
  } catch {
    showWorkspaceFeedback('Network error while sending message.');
  } finally {
    elements.chatSendBtn.disabled = false;
    elements.chatInput.focus();
  }
}

function startWorkspacePolling() {
  stopPolling();
  loadOverview();
  state.overviewTimer = setInterval(() => {
    if (document.visibilityState === 'visible' && state.user?.username) {
      loadOverview();
    }
  }, 3000);
}

function startMessagePolling() {
  clearInterval(state.messageTimer);
  state.messageTimer = setInterval(() => {
    if (document.visibilityState === 'visible' && state.activeFriendId) {
      loadMessages(state.activeFriendId, { incremental: true });
    }
  }, 1200);
}

async function init() {
  showLoadingState();

  elements.tabRegister.addEventListener('click', () => setAuthMode('register', { focusField: true }));
  elements.tabLogin.addEventListener('click', () => setAuthMode('login', { focusField: true }));
  elements.tabRegister.addEventListener('keydown', (event) => {
    if (event.key === 'ArrowRight') {
      event.preventDefault();
      setAuthMode('login');
      elements.tabLogin.focus();
    }
  });
  elements.tabLogin.addEventListener('keydown', (event) => {
    if (event.key === 'ArrowLeft') {
      event.preventDefault();
      setAuthMode('register');
      elements.tabRegister.focus();
    }
  });
  elements.switchToLogin.addEventListener('click', () => setAuthMode('login', { focusField: true }));
  elements.switchToRegister.addEventListener('click', () =>
    setAuthMode('register', { focusField: true })
  );
  elements.navRegisterBtn.addEventListener('click', () =>
    setAuthMode('register', { focusField: true })
  );
  elements.navLoginBtn.addEventListener('click', () => setAuthMode('login', { focusField: true }));

  elements.regPassword.addEventListener('input', updateStrengthMeter);
  elements.registerForm.addEventListener('submit', handleRegisterSubmit);
  elements.loginForm.addEventListener('submit', handleLoginSubmit);
  elements.usernameForm.addEventListener('submit', handleUsernameSubmit);
  elements.logoutButton.addEventListener('click', handleLogout);
  elements.headerLogoutBtn.addEventListener('click', handleLogout);
  elements.headerProfileBtn.addEventListener('click', openProfileModal);
  elements.profileCloseBtn.addEventListener('click', closeProfileModal);
  elements.profileCancelBtn.addEventListener('click', closeProfileModal);
  elements.profileModal.addEventListener('click', (event) => {
    if (event.target === elements.profileModal) {
      closeProfileModal();
    }
  });
  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape' && !elements.profileModal.hidden) {
      closeProfileModal();
    }
  });
  elements.profileForm.addEventListener('submit', handleProfileSubmit);

  elements.tabFriends.addEventListener('click', () => setSidebarTab('friends'));
  elements.tabRequests.addEventListener('click', () => setSidebarTab('requests'));
  elements.friendSearchInput.addEventListener('input', () => {
    clearTimeout(state.searchTimer);
    elements.friendSearchClear.hidden = elements.friendSearchInput.value.length === 0;
    state.searchTimer = setTimeout(performSearch, 200);
  });
  elements.friendSearchClear.addEventListener('click', clearSearch);
  elements.chatBackBtn.addEventListener('click', closeActiveChatMobile);
  elements.chatComposeForm.addEventListener('submit', handleSendMessage);

  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible' && state.user?.username) {
      loadOverview();
      if (state.activeFriendId) {
        loadMessages(state.activeFriendId, { incremental: true });
        markConversationRead(state.activeFriendId);
      }
    }
  });

  wirePasswordToggles();
  wireClearOnInput(registerFieldMap, elements.registerAlert);
  wireClearOnInput(loginFieldMap, elements.loginAlert);
  wireClearOnInput(usernameFieldMap, elements.usernameAlert);
  wireClearOnInput(profileFieldMap, elements.profileAlert);
  updateStrengthMeter();

  try {
    const { ok, data } = await apiRequest('/api/auth/me', { method: 'GET' });
    if (ok && data?.user) {
      showAuthenticatedState(data.user);
      return;
    }
  } catch {
    // Fall back to guest landing page if session probe fails.
  }

  setAuthMode('register');
  showGuestState();
}

init();
