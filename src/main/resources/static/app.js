const EMAIL_PATTERN = /^[a-z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-z0-9-]+(?:\.[a-z0-9-]+)+$/i;
const USERNAME_PATTERN = /^[a-z0-9_]{3,24}$/;
const PRESENCE_IDLE_TIMEOUT_MS = 60000;
const PRESENCE_HEARTBEAT_MS = 20000;
let audioCtx = null;

const state = {
  user: null,
  overview: { incoming: [], outgoing: [], friends: [] },
  groups: [],
  activeSidebarTab: 'friends',
  activeFriendId: null,
  activeFriend: null,
  activePeerTyping: false,
  activeGroupId: null,
  activeGroup: null,
  activeGroupDetail: null,
  activeGroupTypingUsers: [],
  renderedMessageIds: new Set(),
  messageEls: new Map(),
  outgoingReceiptEls: new Map(),
  lastMessageId: 0,
  oldestMessageId: 0,
  hasMoreOlder: false,
  isLoadingOlder: false,
  chatFetchController: null,
  friendChatCache: new Map(),
  groupChatCache: new Map(),
  overviewInFlight: false,
  groupsInFlight: false,
  messagesInFlight: false,
  replyTarget: null,
  highlightTimer: null,
  searchTimer: null,
  overviewTimer: null,
  messageTimer: null,
  feedbackTimer: null,
  groupFeedbackTimer: null,
  typingStopTimer: null,
  lastTypingSentAt: 0,
  activeTypingTarget: null,
  myPresenceStatus: 'ONLINE',
  lastActivityAt: Date.now(),
  presenceTimer: null,
  lastPresenceSentAt: 0,
  lastMouseActivityAt: 0,
  pendingResetToken: null,
  pendingResetEmail: '',
  hasInitializedFriendBaseline: false,
  hasInitializedGroupBaseline: false,
  lastSeenFriendMsgKey: new Map(),
  lastSeenGroupMsgKey: new Map(),
  lastIncomingChimeAt: 0,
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
  panelForgot: document.getElementById('panel-forgot'),
  switchToLogin: document.getElementById('switch-to-login'),
  switchToRegister: document.getElementById('switch-to-register'),
  forgotPasswordBtn: document.getElementById('forgot-password-btn'),
  forgotEmailStep: document.getElementById('forgot-email-step'),
  forgotResetStep: document.getElementById('forgot-reset-step'),
  forgotResetSubtitle: document.getElementById('forgot-reset-subtitle'),
  forgotEmailForm: document.getElementById('forgot-email-form'),
  forgotResetForm: document.getElementById('forgot-reset-form'),
  forgotEmailAlert: document.getElementById('forgot-email-alert'),
  forgotResetAlert: document.getElementById('forgot-reset-alert'),
  forgotEmail: document.getElementById('forgot-email'),
  forgotEmailSubmit: document.getElementById('forgot-email-submit'),
  forgotNewPassword: document.getElementById('forgot-new-password'),
  forgotConfirmPassword: document.getElementById('forgot-confirm-password'),
  forgotStrengthBars: document.getElementById('forgot-strength-bars'),
  forgotStrengthLabel: document.getElementById('forgot-strength-label'),
  forgotSaveBtn: document.getElementById('forgot-save-btn'),
  forgotBackToLogin: document.getElementById('forgot-back-to-login'),
  forgotUseOtherEmail: document.getElementById('forgot-use-other-email'),
  forgotResetBackLogin: document.getElementById('forgot-reset-back-login'),
  registerForm: document.getElementById('register-form'),
  loginForm: document.getElementById('login-form'),
  usernameForm: document.getElementById('username-form'),
  registerAlert: document.getElementById('register-alert'),
  loginSuccess: document.getElementById('login-success'),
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
  myStatusBadge: document.getElementById('my-status-badge'),
  myStatusIndicator: document.getElementById('my-status-indicator'),
  myStatusText: document.getElementById('my-status-text'),
  friendSearchInput: document.getElementById('friend-search-input'),
  friendSearchClear: document.getElementById('friend-search-clear'),
  searchResultsBox: document.getElementById('search-results-box'),
  searchResultsList: document.getElementById('search-results-list'),
  workspaceFeedback: document.getElementById('workspace-feedback'),
  tabFriends: document.getElementById('tab-friends'),
  tabGroups: document.getElementById('tab-groups'),
  tabRequests: document.getElementById('tab-requests'),
  panelFriends: document.getElementById('panel-friends'),
  panelGroups: document.getElementById('panel-groups'),
  panelRequests: document.getElementById('panel-requests'),
  friendsCount: document.getElementById('friends-count'),
  groupsCount: document.getElementById('groups-count'),
  requestsBadge: document.getElementById('requests-badge'),
  friendsList: document.getElementById('friends-list'),
  friendsEmpty: document.getElementById('friends-empty'),
  newGroupBtn: document.getElementById('new-group-btn'),
  emptyNewGroupBtn: document.getElementById('empty-new-group-btn'),
  groupsList: document.getElementById('groups-list'),
  groupsEmpty: document.getElementById('groups-empty'),
  incomingRequestsList: document.getElementById('incoming-requests-list'),
  incomingEmpty: document.getElementById('incoming-empty'),
  outgoingRequestsList: document.getElementById('outgoing-requests-list'),
  outgoingEmpty: document.getElementById('outgoing-empty'),
  chatEmptyState: document.getElementById('chat-empty-state'),
  chatActive: document.getElementById('chat-active'),
  chatBackBtn: document.getElementById('chat-back-btn'),
  chatPeerAvatar: document.getElementById('chat-peer-avatar'),
  chatPeerPresence: document.getElementById('chat-peer-presence'),
  chatPeerName: document.getElementById('chat-peer-name'),
  chatPeerHandle: document.getElementById('chat-peer-handle'),
  chatStatusPill: document.getElementById('chat-status-pill'),
  groupInfoBtn: document.getElementById('group-info-btn'),
  chatMessages: document.getElementById('chat-messages'),
  chatTypingBar: document.getElementById('chat-typing-bar'),
  chatTypingText: document.getElementById('chat-typing-text'),
  chatRestrictionBanner: document.getElementById('chat-restriction-banner'),
  chatRestrictionText: document.getElementById('chat-restriction-text'),
  bannerAllowMessagingBtn: document.getElementById('banner-allow-messaging-btn'),
  chatReplyBar: document.getElementById('chat-reply-bar'),
  chatReplyAuthor: document.getElementById('chat-reply-author'),
  chatReplyText: document.getElementById('chat-reply-text'),
  chatReplyCancelBtn: document.getElementById('chat-reply-cancel-btn'),
  chatComposeForm: document.getElementById('chat-compose-form'),
  chatInput: document.getElementById('chat-input'),
  chatSendBtn: document.getElementById('chat-send-btn'),
  chatLockedBar: document.getElementById('chat-locked-bar'),
  chatLockedText: document.getElementById('chat-locked-text'),
  profileModal: document.getElementById('profile-modal'),
  profileCloseBtn: document.getElementById('profile-close-btn'),
  profileCancelBtn: document.getElementById('profile-cancel-btn'),
  profileSaveBtn: document.getElementById('profile-save-btn'),
  tabAccountProfile: document.getElementById('tab-account-profile'),
  tabAccountPassword: document.getElementById('tab-account-password'),
  panelAccountProfile: document.getElementById('panel-account-profile'),
  panelAccountPassword: document.getElementById('panel-account-password'),
  profileForm: document.getElementById('profile-form'),
  profileAlert: document.getElementById('profile-alert'),
  profileFirstName: document.getElementById('profile-first-name'),
  profileLastName: document.getElementById('profile-last-name'),
  profileUsername: document.getElementById('profile-username'),
  profileEmail: document.getElementById('profile-email'),
  accountPasswordAlert: document.getElementById('account-password-alert'),
  accountPasswordForm: document.getElementById('account-password-form'),
  accountCurrentPassword: document.getElementById('account-current-password'),
  accountNewPassword: document.getElementById('account-new-password'),
  accountConfirmPassword: document.getElementById('account-confirm-password'),
  accountStrengthBars: document.getElementById('account-strength-bars'),
  accountStrengthLabel: document.getElementById('account-strength-label'),
  accountPasswordCancelBtn: document.getElementById('account-password-cancel-btn'),
  accountPasswordSaveBtn: document.getElementById('account-password-save-btn'),
  createGroupModal: document.getElementById('create-group-modal'),
  createGroupCloseBtn: document.getElementById('create-group-close-btn'),
  createGroupCancelBtn: document.getElementById('create-group-cancel-btn'),
  createGroupSubmitBtn: document.getElementById('create-group-submit-btn'),
  createGroupForm: document.getElementById('create-group-form'),
  createGroupAlert: document.getElementById('create-group-alert'),
  createGroupName: document.getElementById('create-group-name'),
  createGroupSelectedCount: document.getElementById('create-group-selected-count'),
  createGroupFriendsList: document.getElementById('create-group-friends-list'),
  createGroupFriendsEmpty: document.getElementById('create-group-friends-empty'),
  groupInfoModal: document.getElementById('group-info-modal'),
  groupInfoRoleTag: document.getElementById('group-info-role-tag'),
  groupInfoTitle: document.getElementById('group-info-title'),
  groupInfoCloseBtn: document.getElementById('group-info-close-btn'),
  groupInfoAlert: document.getElementById('group-info-alert'),
  groupInfoFeedback: document.getElementById('group-info-feedback'),
  groupRenameSection: document.getElementById('group-rename-section'),
  groupRenameForm: document.getElementById('group-rename-form'),
  groupRenameInput: document.getElementById('group-rename-input'),
  groupRenameSubmitBtn: document.getElementById('group-rename-submit-btn'),
  groupMessagingStatusText: document.getElementById('group-messaging-status-text'),
  groupToggleMessagingBtn: document.getElementById('group-toggle-messaging-btn'),
  groupAddSection: document.getElementById('group-add-section'),
  groupAddFriendsList: document.getElementById('group-add-friends-list'),
  groupAddFriendsEmpty: document.getElementById('group-add-friends-empty'),
  groupMembersCount: document.getElementById('group-members-count'),
  groupMembersList: document.getElementById('group-members-list'),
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

const createGroupFieldMap = {
  name: {
    input: elements.createGroupName,
    err: document.getElementById('err-create-group-name'),
  },
};

const renameGroupFieldMap = {
  name: {
    input: elements.groupRenameInput,
    err: document.getElementById('err-group-rename'),
  },
};

const forgotEmailFieldMap = {
  email: {
    input: elements.forgotEmail,
    err: document.getElementById('err-forgot-email'),
  },
};

const forgotResetFieldMap = {
  newPassword: {
    input: elements.forgotNewPassword,
    err: document.getElementById('err-forgot-new-password'),
  },
  confirmPassword: {
    input: elements.forgotConfirmPassword,
    err: document.getElementById('err-forgot-confirm-password'),
  },
};

const accountPasswordFieldMap = {
  currentPassword: {
    input: elements.accountCurrentPassword,
    err: document.getElementById('err-account-current-password'),
  },
  newPassword: {
    input: elements.accountNewPassword,
    err: document.getElementById('err-account-new-password'),
  },
  confirmPassword: {
    input: elements.accountConfirmPassword,
    err: document.getElementById('err-account-confirm-password'),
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

function setAuthMode(mode, { focusField = false, preserveLoginSuccess = false } = {}) {
  const isRegister = mode === 'register';
  const isLogin = mode === 'login';
  const isForgot = mode === 'forgot';

  elements.tabRegister.classList.toggle('is-active', isRegister);
  elements.tabRegister.setAttribute('aria-selected', String(isRegister));
  elements.panelRegister.hidden = !isRegister;

  elements.tabLogin.classList.toggle('is-active', isLogin || isForgot);
  elements.tabLogin.setAttribute('aria-selected', String(isLogin));
  elements.panelLogin.hidden = !isLogin;
  elements.panelForgot.hidden = !isForgot;

  if (!preserveLoginSuccess) {
    elements.loginSuccess.hidden = true;
    elements.loginSuccess.textContent = '';
  }

  if (isRegister) {
    clearFormFeedback(loginFieldMap, elements.loginAlert);
    clearFormFeedback(forgotEmailFieldMap, elements.forgotEmailAlert);
    clearFormFeedback(forgotResetFieldMap, elements.forgotResetAlert);
    if (focusField) elements.regFirstName.focus();
  } else if (isLogin) {
    clearFormFeedback(registerFieldMap, elements.registerAlert);
    clearFormFeedback(forgotEmailFieldMap, elements.forgotEmailAlert);
    clearFormFeedback(forgotResetFieldMap, elements.forgotResetAlert);
    if (focusField) elements.loginEmail.focus();
  } else if (isForgot) {
    clearFormFeedback(registerFieldMap, elements.registerAlert);
    clearFormFeedback(loginFieldMap, elements.loginAlert);
    clearFormFeedback(forgotEmailFieldMap, elements.forgotEmailAlert);
    clearFormFeedback(forgotResetFieldMap, elements.forgotResetAlert);
    state.pendingResetToken = null;
    state.pendingResetEmail = '';
    elements.forgotEmailStep.hidden = false;
    elements.forgotResetStep.hidden = true;
    elements.forgotResetForm.reset();
    updateStrengthMeterFor(
      elements.forgotNewPassword,
      elements.forgotStrengthBars,
      elements.forgotStrengthLabel
    );
    if (!elements.forgotEmail.value && elements.loginEmail.value.trim()) {
      elements.forgotEmail.value = elements.loginEmail.value.trim();
    }
    if (focusField) elements.forgotEmail.focus();
  }
}

function setSidebarTab(tab) {
  const isFriends = tab === 'friends';
  const isGroups = tab === 'groups';
  const isRequests = tab === 'requests';
  state.activeSidebarTab = tab;

  elements.tabFriends.classList.toggle('is-active', isFriends);
  elements.tabFriends.setAttribute('aria-selected', String(isFriends));
  elements.panelFriends.hidden = !isFriends;

  elements.tabGroups.classList.toggle('is-active', isGroups);
  elements.tabGroups.setAttribute('aria-selected', String(isGroups));
  elements.panelGroups.hidden = !isGroups;

  elements.tabRequests.classList.toggle('is-active', isRequests);
  elements.tabRequests.setAttribute('aria-selected', String(isRequests));
  elements.panelRequests.hidden = !isRequests;
}

function stopPolling() {
  clearInterval(state.overviewTimer);
  clearInterval(state.messageTimer);
  clearInterval(state.presenceTimer);
  clearTimeout(state.searchTimer);
  state.overviewTimer = null;
  state.messageTimer = null;
  state.presenceTimer = null;
  state.searchTimer = null;
}

function showLoadingState() {
  stopPolling();
  elements.body.dataset.authState = 'loading';
  elements.body.dataset.view = 'loading';
  elements.loadingView.hidden = false;
  elements.landingView.hidden = true;
  elements.welcomeView.hidden = true;
  elements.workspaceView.hidden = true;
}

function resetActiveMessagesState({ loadingText = null } = {}) {
  state.renderedMessageIds.clear();
  state.messageEls.clear();
  state.outgoingReceiptEls.clear();
  state.lastMessageId = 0;
  state.oldestMessageId = 0;
  state.hasMoreOlder = false;
  state.isLoadingOlder = false;
  elements.chatMessages.textContent = '';
  if (loadingText) {
    const loading = document.createElement('p');
    loading.className = 'chat-day-empty chat-day-loading';
    loading.textContent = loadingText;
    elements.chatMessages.appendChild(loading);
  }
}

function showGuestState() {
  stopPolling();
  stopActiveTyping({ keepalive: false });
  if (state.chatFetchController) {
    state.chatFetchController.abort();
    state.chatFetchController = null;
  }
  state.user = null;
  state.overview = { incoming: [], outgoing: [], friends: [] };
  state.groups = [];
  state.activeFriendId = null;
  state.activeFriend = null;
  state.activePeerTyping = false;
  state.activeGroupId = null;
  state.activeGroup = null;
  state.activeGroupDetail = null;
  state.activeGroupTypingUsers = [];
  state.friendChatCache.clear();
  state.groupChatCache.clear();
  state.overviewInFlight = false;
  state.groupsInFlight = false;
  state.messagesInFlight = false;
  state.pendingResetToken = null;
  state.pendingResetEmail = '';
  state.hasInitializedFriendBaseline = false;
  state.hasInitializedGroupBaseline = false;
  state.lastSeenFriendMsgKey.clear();
  state.lastSeenGroupMsgKey.clear();
  resetActiveMessagesState();
  clearReplyTarget();
  syncChatTypingUi();

  elements.body.dataset.authState = 'guest';
  elements.body.dataset.view = 'landing';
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
  elements.createGroupModal.hidden = true;
  elements.groupInfoModal.hidden = true;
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

function getGroupInitials(name = '') {
  const words = name.trim().split(/\s+/).filter(Boolean);
  if (words.length >= 2) {
    return (words[0].charAt(0) + words[1].charAt(0)).toUpperCase();
  }
  const single = words[0] || '';
  return single.slice(0, 2).toUpperCase() || 'GR';
}

function configureAmbientAudioSession() {
  try {
    if (navigator.audioSession && 'type' in navigator.audioSession) {
      if (navigator.audioSession.type === 'auto' || navigator.audioSession.type === 'playback') {
        // 'ambient' follows device silent switches and does not interrupt background media.
        navigator.audioSession.type = 'ambient';
      }
    }
  } catch {
    // Ignore when AudioSession API is unavailable or read-only.
  }
}

function getAudioContext() {
  if (audioCtx) return audioCtx;
  configureAmbientAudioSession();
  const AudioContextCtor = window.AudioContext || window.webkitAudioContext;
  if (!AudioContextCtor) return null;
  audioCtx = new AudioContextCtor();
  return audioCtx;
}

function unlockNotificationAudio() {
  const ctx = getAudioContext();
  if (ctx && ctx.state === 'suspended') {
    ctx.resume().catch(() => {});
  }
}

function playTone(ctx, frequency, startTime, duration, peakGain) {
  const osc = ctx.createOscillator();
  const gain = ctx.createGain();
  osc.type = 'sine';
  osc.frequency.setValueAtTime(frequency, startTime);

  gain.gain.setValueAtTime(0.0001, startTime);
  gain.gain.exponentialRampToValueAtTime(peakGain, startTime + 0.012);
  gain.gain.exponentialRampToValueAtTime(0.0001, startTime + duration);

  osc.connect(gain);
  gain.connect(ctx.destination);
  osc.start(startTime);
  osc.stop(startTime + duration + 0.02);
}

function playNotificationSound(kind = 'incoming') {
  const nowMs = Date.now();
  if (kind === 'incoming' && nowMs - state.lastIncomingChimeAt < 400) {
    return;
  }

  const ctx = getAudioContext();
  if (!ctx) return;

  const trigger = () => {
    const now = ctx.currentTime;
    if (kind === 'outgoing') {
      playTone(ctx, 587.33, now, 0.055, 0.05);
      playTone(ctx, 783.99, now + 0.03, 0.06, 0.045);
    } else {
      state.lastIncomingChimeAt = Date.now();
      playTone(ctx, 880, now, 0.14, 0.12);
      playTone(ctx, 1174.66, now + 0.085, 0.22, 0.14);
    }
  };

  if (ctx.state === 'suspended') {
    ctx.resume().then(trigger).catch(() => {});
  } else {
    trigger();
  }
}

function buildMessageActivityKey(timestamp, senderId, content) {
  if (!timestamp && !content) return '';
  return `${timestamp || ''}|${senderId || ''}|${content || ''}`;
}

function normalizePresenceStatus(status) {
  if (status === 'ONLINE' || status === 'AWAY') return status;
  return 'OFFLINE';
}

function formatPresenceLabel(status) {
  const normalized = normalizePresenceStatus(status);
  if (normalized === 'ONLINE') return 'Online';
  if (normalized === 'AWAY') return 'Away';
  return 'Offline';
}

function createPresenceCrossSvg() {
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.setAttribute('class', 'presence-cross-icon');
  svg.setAttribute('viewBox', '0 0 12 12');
  svg.setAttribute('fill', 'none');
  svg.setAttribute('aria-hidden', 'true');

  const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
  path.setAttribute('d', 'M3.2 3.2L8.8 8.8M8.8 3.2L3.2 8.8');
  path.setAttribute('stroke', 'currentColor');
  path.setAttribute('stroke-width', '1.8');
  path.setAttribute('stroke-linecap', 'round');

  svg.appendChild(path);
  return svg;
}

function applyPresenceBadgeState(badgeEl, status) {
  if (!badgeEl) return;
  const normalized = normalizePresenceStatus(status);
  const label = formatPresenceLabel(normalized);
  badgeEl.classList.remove('is-online', 'is-away', 'is-offline');
  badgeEl.classList.add(`is-${normalized.toLowerCase()}`);
  badgeEl.title = label;
  badgeEl.setAttribute('aria-label', label);
  badgeEl.textContent = '';
  if (normalized === 'OFFLINE') {
    badgeEl.appendChild(createPresenceCrossSvg());
  }
}

function createPresenceBadge(status, { inline = false } = {}) {
  const badge = document.createElement('span');
  badge.className = `presence-badge${inline ? ' is-inline' : ''}`;
  applyPresenceBadgeState(badge, status);
  return badge;
}

function syncOwnPresenceUi() {
  if (!elements.myStatusIndicator || !elements.myStatusText) return;
  const status = state.myPresenceStatus === 'AWAY' ? 'AWAY' : 'ONLINE';
  const label = formatPresenceLabel(status);
  applyPresenceBadgeState(elements.myStatusIndicator, status);
  elements.myStatusText.textContent = label;
  if (elements.myStatusBadge) {
    elements.myStatusBadge.title = label;
  }
}

function syncActivePeerPresenceUi(status) {
  if (!state.activeFriendId) {
    if (elements.chatPeerPresence) {
      elements.chatPeerPresence.hidden = true;
    }
    return;
  }
  const normalized = normalizePresenceStatus(status);
  if (elements.chatPeerPresence) {
    elements.chatPeerPresence.hidden = false;
    applyPresenceBadgeState(elements.chatPeerPresence, normalized);
  }
  elements.chatStatusPill.textContent = '';
  elements.chatStatusPill.append(
    createPresenceBadge(normalized, { inline: true }),
    document.createTextNode(formatPresenceLabel(normalized).toUpperCase())
  );
}

function sendPresenceSignal(active, { keepalive = false } = {}) {
  if (!state.user?.username) return;
  state.lastPresenceSentAt = Date.now();
  fetch('/api/users/presence', {
    method: 'POST',
    credentials: 'same-origin',
    keepalive,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ active: Boolean(active) }),
  }).catch(() => {
    // Ephemeral presence heartbeat degrades cleanly on transient network failures.
  });
}

function recordUserActivity({ forceSend = false } = {}) {
  state.lastActivityAt = Date.now();
  if (!state.user?.username || document.visibilityState !== 'visible') return;
  if (state.myPresenceStatus !== 'ONLINE' || forceSend) {
    state.myPresenceStatus = 'ONLINE';
    syncOwnPresenceUi();
    sendPresenceSignal(true);
  }
}

function setOwnPresenceAway({ keepalive = false } = {}) {
  if (!state.user?.username) return;
  if (state.myPresenceStatus !== 'AWAY') {
    state.myPresenceStatus = 'AWAY';
    syncOwnPresenceUi();
  }
  sendPresenceSignal(false, { keepalive });
}

function startPresenceTracking() {
  clearInterval(state.presenceTimer);
  state.lastActivityAt = Date.now();
  state.myPresenceStatus = document.visibilityState === 'visible' ? 'ONLINE' : 'AWAY';
  syncOwnPresenceUi();
  sendPresenceSignal(state.myPresenceStatus === 'ONLINE');

  state.presenceTimer = setInterval(() => {
    if (!state.user?.username) return;
    const isAway =
      document.visibilityState !== 'visible' ||
      Date.now() - state.lastActivityAt >= PRESENCE_IDLE_TIMEOUT_MS;
    const nextStatus = isAway ? 'AWAY' : 'ONLINE';
    if (nextStatus !== state.myPresenceStatus) {
      state.myPresenceStatus = nextStatus;
      syncOwnPresenceUi();
      sendPresenceSignal(!isAway);
    } else if (
      nextStatus === 'ONLINE' &&
      Date.now() - state.lastPresenceSentAt >= PRESENCE_HEARTBEAT_MS
    ) {
      sendPresenceSignal(true);
    }
  }, 5000);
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
    elements.body.dataset.view = 'welcome';
    elements.brandTag.textContent = 'ONBOARDING';
    elements.headerUserName.textContent = `Hi, ${displayName}`;
    elements.headerUserName.hidden = false;
    elements.headerProfileBtn.hidden = true;
    elements.profileModal.hidden = true;
    elements.createGroupModal.hidden = true;
    elements.groupInfoModal.hidden = true;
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

  elements.body.dataset.view = 'workspace';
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

  startPresenceTracking();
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

function updateStrengthMeterFor(inputEl, barsEl, labelEl) {
  const { level, label } = evaluatePasswordStrength(inputEl.value);
  barsEl.dataset.level = String(level);
  labelEl.textContent = label;
}

function updateStrengthMeter() {
  updateStrengthMeterFor(elements.regPassword, elements.strengthBars, elements.strengthLabel);
}

function resetPasswordInputTypes(containerEl) {
  const toggles = containerEl.querySelectorAll('.password-toggle');
  for (const btn of toggles) {
    const targetId = btn.getAttribute('data-toggle-for');
    const input = document.getElementById(targetId);
    if (input) input.type = 'password';
    btn.setAttribute('aria-pressed', 'false');
    btn.setAttribute('aria-label', 'Show password');
  }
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
  elements.loginSuccess.hidden = true;
  elements.loginSuccess.textContent = '';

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

async function handleForgotEmailSubmit(event) {
  event.preventDefault();
  clearFormFeedback(forgotEmailFieldMap, elements.forgotEmailAlert);

  const email = elements.forgotEmail.value.trim();
  if (!email) {
    applyFieldErrors(forgotEmailFieldMap, { email: 'Email ID is required.' });
    elements.forgotEmail.focus();
    return;
  }
  if (!EMAIL_PATTERN.test(email)) {
    applyFieldErrors(forgotEmailFieldMap, { email: 'Enter a valid email address.' });
    elements.forgotEmail.focus();
    return;
  }

  setSubmitting(elements.forgotEmailSubmit, true, 'Continue', 'Checking…');
  try {
    const { ok, data } = await apiRequest('/api/auth/forgot-password', {
      method: 'POST',
      body: JSON.stringify({ email }),
    });

    if (!ok || !data?.resetToken) {
      if (data?.errors) applyFieldErrors(forgotEmailFieldMap, data.errors);
      showAlert(
        elements.forgotEmailAlert,
        data?.error || 'Could not locate an account with that email.'
      );
      return;
    }

    state.pendingResetToken = data.resetToken;
    state.pendingResetEmail = data.email || email;
    elements.forgotResetSubtitle.textContent = `Create a new password for ${state.pendingResetEmail}.`;
    clearFormFeedback(forgotResetFieldMap, elements.forgotResetAlert);
    elements.forgotResetForm.reset();
    resetPasswordInputTypes(elements.forgotResetForm);
    updateStrengthMeterFor(
      elements.forgotNewPassword,
      elements.forgotStrengthBars,
      elements.forgotStrengthLabel
    );
    elements.forgotEmailStep.hidden = true;
    elements.forgotResetStep.hidden = false;
    elements.forgotNewPassword.focus();
  } catch {
    showAlert(elements.forgotEmailAlert, 'Network error. Please try again.');
  } finally {
    setSubmitting(elements.forgotEmailSubmit, false, 'Continue', 'Checking…');
  }
}

async function handleForgotResetSubmit(event) {
  event.preventDefault();
  clearFormFeedback(forgotResetFieldMap, elements.forgotResetAlert);

  const newPassword = elements.forgotNewPassword.value;
  const confirmPassword = elements.forgotConfirmPassword.value;
  const clientErrors = {};

  if (!newPassword) {
    clientErrors.newPassword = 'New password is required.';
  } else if (newPassword.length < 8) {
    clientErrors.newPassword = 'Password must be at least 8 characters.';
  }
  if (!confirmPassword) {
    clientErrors.confirmPassword = 'Confirm your new password.';
  } else if (newPassword && confirmPassword !== newPassword) {
    clientErrors.confirmPassword = 'Passwords do not match.';
  }

  if (Object.keys(clientErrors).length > 0) {
    applyFieldErrors(forgotResetFieldMap, clientErrors);
    const firstInvalidKey = Object.keys(clientErrors)[0];
    forgotResetFieldMap[firstInvalidKey]?.input.focus();
    return;
  }

  if (!state.pendingResetToken) {
    showAlert(elements.forgotResetAlert, 'Reset session expired. Please enter your email again.');
    return;
  }

  setSubmitting(elements.forgotSaveBtn, true, 'Save password', 'Saving…');
  try {
    const { ok, data } = await apiRequest('/api/auth/reset-password', {
      method: 'POST',
      body: JSON.stringify({
        token: state.pendingResetToken,
        newPassword,
      }),
    });

    if (!ok) {
      if (data?.errors) applyFieldErrors(forgotResetFieldMap, data.errors);
      showAlert(elements.forgotResetAlert, data?.error || 'Could not reset password.');
      return;
    }

    const emailToPrefill = state.pendingResetEmail || elements.forgotEmail.value.trim();
    state.pendingResetToken = null;
    state.pendingResetEmail = '';
    elements.forgotEmailForm.reset();
    elements.forgotResetForm.reset();
    resetPasswordInputTypes(elements.forgotResetForm);
    elements.loginEmail.value = emailToPrefill;
    elements.loginPassword.value = '';
    elements.loginSuccess.textContent =
      'Password updated. You can now log in with your new password.';
    elements.loginSuccess.hidden = false;
    setAuthMode('login', { preserveLoginSuccess: true });
    elements.loginPassword.focus();
  } catch {
    showAlert(elements.forgotResetAlert, 'Network error. Please try again.');
  } finally {
    setSubmitting(elements.forgotSaveBtn, false, 'Save password', 'Saving…');
  }
}

function setAccountModalTab(tab, { focusField = false } = {}) {
  const isProfile = tab === 'profile';
  elements.tabAccountProfile.classList.toggle('is-active', isProfile);
  elements.tabAccountProfile.setAttribute('aria-selected', String(isProfile));
  elements.panelAccountProfile.hidden = !isProfile;

  elements.tabAccountPassword.classList.toggle('is-active', !isProfile);
  elements.tabAccountPassword.setAttribute('aria-selected', String(!isProfile));
  elements.panelAccountPassword.hidden = isProfile;

  if (isProfile) {
    clearFormFeedback(accountPasswordFieldMap, elements.accountPasswordAlert);
    if (focusField) elements.profileFirstName.focus();
  } else {
    clearFormFeedback(profileFieldMap, elements.profileAlert);
    if (focusField) elements.accountCurrentPassword.focus();
  }
}

function openProfileModal() {
  if (!state.user) return;
  clearFormFeedback(profileFieldMap, elements.profileAlert);
  clearFormFeedback(accountPasswordFieldMap, elements.accountPasswordAlert);
  elements.profileFirstName.value = state.user.firstName || '';
  elements.profileLastName.value = state.user.lastName || '';
  elements.profileUsername.value = state.user.username || '';
  elements.profileEmail.value = state.user.email || '';
  elements.accountPasswordForm.reset();
  resetPasswordInputTypes(elements.accountPasswordForm);
  updateStrengthMeterFor(
    elements.accountNewPassword,
    elements.accountStrengthBars,
    elements.accountStrengthLabel
  );
  setAccountModalTab('profile');
  elements.profileModal.hidden = false;
  elements.profileFirstName.focus();
}

function closeProfileModal() {
  elements.profileModal.hidden = true;
  clearFormFeedback(profileFieldMap, elements.profileAlert);
  clearFormFeedback(accountPasswordFieldMap, elements.accountPasswordAlert);
  elements.accountPasswordForm.reset();
  resetPasswordInputTypes(elements.accountPasswordForm);
}

async function handleAccountPasswordSubmit(event) {
  event.preventDefault();
  clearFormFeedback(accountPasswordFieldMap, elements.accountPasswordAlert);

  const currentPassword = elements.accountCurrentPassword.value;
  const newPassword = elements.accountNewPassword.value;
  const confirmPassword = elements.accountConfirmPassword.value;
  const clientErrors = {};

  if (!currentPassword) {
    clientErrors.currentPassword = 'Current password is required.';
  }
  if (!newPassword) {
    clientErrors.newPassword = 'New password is required.';
  } else if (newPassword.length < 8) {
    clientErrors.newPassword = 'Password must be at least 8 characters.';
  }
  if (!confirmPassword) {
    clientErrors.confirmPassword = 'Confirm your new password.';
  } else if (newPassword && confirmPassword !== newPassword) {
    clientErrors.confirmPassword = 'Passwords do not match.';
  }

  if (Object.keys(clientErrors).length > 0) {
    applyFieldErrors(accountPasswordFieldMap, clientErrors);
    const firstInvalidKey = Object.keys(clientErrors)[0];
    accountPasswordFieldMap[firstInvalidKey]?.input.focus();
    return;
  }

  setSubmitting(elements.accountPasswordSaveBtn, true, 'Save password', 'Saving…');
  try {
    const { ok, status, data } = await apiRequest('/api/users/password', {
      method: 'PUT',
      body: JSON.stringify({ currentPassword, newPassword }),
    });

    if (status === 401) {
      closeProfileModal();
      showGuestState();
      return;
    }

    if (!ok) {
      if (data?.errors) applyFieldErrors(accountPasswordFieldMap, data.errors);
      showAlert(
        elements.accountPasswordAlert,
        data?.error || 'Could not update your password.'
      );
      return;
    }

    closeProfileModal();
    showWorkspaceFeedback('Password updated successfully.');
  } catch {
    showAlert(elements.accountPasswordAlert, 'Network error. Please try again.');
  } finally {
    setSubmitting(elements.accountPasswordSaveBtn, false, 'Save password', 'Saving…');
  }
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
    closeCreateGroupModal();
    closeGroupInfoModal();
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

  const nameRow = document.createElement('div');
  nameRow.className = 'person-name-row';

  const name = document.createElement('p');
  name.className = 'person-name';
  name.textContent = person.fullName;
  nameRow.appendChild(name);
  if (person.status) {
    nameRow.appendChild(createPresenceBadge(person.status, { inline: true }));
  }

  const handle = document.createElement('p');
  handle.className = 'person-handle';
  handle.textContent = `@${person.username}`;

  info.append(nameRow, handle);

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

    const avatarWrap = document.createElement('div');
    avatarWrap.className = 'avatar-wrap';

    const avatar = document.createElement('div');
    avatar.className = 'avatar-circle';
    avatar.textContent = getInitials(friend.firstName, friend.lastName);

    avatarWrap.append(avatar, createPresenceBadge(friend.status));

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
    const previewText = document.createElement('span');
    previewText.className = 'friend-preview-text';

    if (item.peerTyping) {
      previewText.classList.add('is-typing-preview');
      previewText.textContent = 'typing…';
    } else {
      if (item.lastMessage && item.lastMessageSenderId === state.user?.id && item.lastMessageStatus) {
        const receipt = createReceiptSpan(item.lastMessageStatus);
        preview.appendChild(receipt);
      }
      previewText.textContent = item.lastMessage
        ? `@${friend.username} · ${item.lastMessage}`
        : `@${friend.username} · Tap to start chatting`;
    }
    preview.appendChild(previewText);

    meta.append(top, preview);
    btn.append(avatarWrap, meta);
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
  if (!state.user?.username || state.overviewInFlight) return;
  state.overviewInFlight = true;
  try {
    const { ok, status, data } = await apiRequest('/api/friends/requests', { method: 'GET' });
    if (status === 401) {
      showGuestState();
      return;
    }
    if (!ok || !data) return;

    let hasNewIncoming = false;
    for (const item of data.friends || []) {
      const friendId = item.friend?.id;
      if (!friendId) continue;
      if (friendId === state.activeFriendId) {
        state.activeFriend = item.friend;
        state.activePeerTyping = Boolean(item.peerTyping);
      }
      const key = buildMessageActivityKey(
        item.lastMessageAt,
        item.lastMessageSenderId,
        item.lastMessage
      );
      const prevKey = state.lastSeenFriendMsgKey.get(friendId) || '';
      state.lastSeenFriendMsgKey.set(friendId, key);

      if (
        state.hasInitializedFriendBaseline &&
        key &&
        key !== prevKey &&
        item.lastMessageSenderId !== state.user?.id &&
        friendId !== state.activeFriendId
      ) {
        hasNewIncoming = true;
      }
    }
    state.hasInitializedFriendBaseline = true;

    state.overview = data;
    renderOverview();
    if (state.activeFriendId) {
      syncActivePeerPresenceUi(state.activeFriend?.status);
      syncChatTypingUi();
    }

    if (hasNewIncoming) {
      playNotificationSound('incoming');
    }
  } catch {
    // Ignore transient network errors; next poll retries automatically.
  } finally {
    state.overviewInFlight = false;
  }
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

function formatReplyAuthorLabel(person) {
  if (!person) return '';
  if (person.senderId === state.user?.id) return 'You';
  return person.senderFullName || `@${person.senderUsername}`;
}

function setReplyTarget(msg) {
  if (!msg || elements.chatComposeForm.hidden) return;
  state.replyTarget = {
    id: msg.id,
    senderId: msg.senderId,
    senderUsername: msg.senderUsername,
    senderFullName: msg.senderFullName,
    content: msg.content,
  };
  elements.chatReplyAuthor.textContent = `Replying to ${formatReplyAuthorLabel(msg)}`;
  elements.chatReplyText.textContent = msg.content;
  elements.chatReplyBar.hidden = false;
  elements.chatInput.focus();
}

function clearReplyTarget() {
  state.replyTarget = null;
  if (elements.chatReplyBar) {
    elements.chatReplyBar.hidden = true;
    elements.chatReplyAuthor.textContent = '';
    elements.chatReplyText.textContent = '';
  }
}

function scrollToMessageById(messageId) {
  const targetRow = state.messageEls.get(messageId);
  if (!targetRow) return;
  targetRow.scrollIntoView({ behavior: 'smooth', block: 'center' });
  for (const el of elements.chatMessages.querySelectorAll('.msg-row.is-highlighted')) {
    el.classList.remove('is-highlighted');
  }
  targetRow.classList.add('is-highlighted');
  clearTimeout(state.highlightTimer);
  state.highlightTimer = setTimeout(() => {
    targetRow.classList.remove('is-highlighted');
  }, 1400);
}

function createQuoteElement(replyTo) {
  const quoteBtn = document.createElement('button');
  quoteBtn.type = 'button';
  quoteBtn.className = 'msg-quote';
  quoteBtn.setAttribute('aria-label', `Jump to message from ${formatReplyAuthorLabel(replyTo)}`);
  quoteBtn.addEventListener('click', () => scrollToMessageById(replyTo.id));

  const author = document.createElement('span');
  author.className = 'msg-quote-author';
  author.textContent = formatReplyAuthorLabel(replyTo);

  const text = document.createElement('span');
  text.className = 'msg-quote-text';
  text.textContent = replyTo.content;

  quoteBtn.append(author, text);
  return quoteBtn;
}

function createReplyActionButton(msg) {
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.className = 'msg-reply-btn';
  btn.title = 'Reply';
  btn.setAttribute('aria-label', 'Reply to message');

  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.setAttribute('viewBox', '0 0 20 20');
  svg.setAttribute('fill', 'none');
  svg.setAttribute('aria-hidden', 'true');
  svg.setAttribute('class', 'msg-reply-icon');

  const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
  path.setAttribute('d', 'M8.5 5.5L4 10L8.5 14.5M4.5 10H12.5C14.7 10 16.5 11.8 16.5 14V15');
  path.setAttribute('stroke', 'currentColor');
  path.setAttribute('stroke-width', '1.6');
  path.setAttribute('stroke-linecap', 'round');
  path.setAttribute('stroke-linejoin', 'round');

  svg.appendChild(path);
  btn.appendChild(svg);
  btn.addEventListener('click', () => setReplyTarget(msg));
  return btn;
}

function renderMessageRow(msg, { isGroup = false, insertBeforeEl = null } = {}) {
  if (state.renderedMessageIds.has(msg.id)) return false;
  state.renderedMessageIds.add(msg.id);
  if (msg.id > state.lastMessageId) state.lastMessageId = msg.id;
  if (state.oldestMessageId === 0 || msg.id < state.oldestMessageId) {
    state.oldestMessageId = msg.id;
  }

  const emptyBanner = elements.chatMessages.querySelector('.chat-day-empty');
  if (emptyBanner) emptyBanner.remove();

  const isMine = msg.senderId === state.user?.id;
  const row = document.createElement('div');
  row.className = `msg-row ${isMine ? 'is-mine' : 'is-theirs'}`;
  row.dataset.messageId = String(msg.id);
  state.messageEls.set(msg.id, row);

  const bubble = document.createElement('div');
  bubble.className = 'msg-bubble';
  const hasSender = isGroup && !isMine;
  const hasQuote = Boolean(msg.replyTo);

  if (hasSender || hasQuote) {
    bubble.classList.add('has-rich-content');
    if (hasSender) {
      const senderLine = document.createElement('div');
      senderLine.className = 'msg-sender-line';

      const senderName = document.createElement('span');
      senderName.className = 'msg-sender-name';
      senderName.textContent = msg.senderFullName;

      const senderHandle = document.createElement('span');
      senderHandle.className = 'msg-sender-handle';
      senderHandle.textContent = `@${msg.senderUsername}`;

      senderLine.append(senderName, senderHandle);
      if (msg.senderRole === 'ADMIN') {
        const adminTag = document.createElement('span');
        adminTag.className = 'role-tag';
        adminTag.textContent = 'ADMIN';
        senderLine.appendChild(adminTag);
      }
      bubble.appendChild(senderLine);
    }

    if (hasQuote) {
      bubble.appendChild(createQuoteElement(msg.replyTo));
    }

    const msgText = document.createElement('div');
    msgText.className = 'msg-text';
    msgText.textContent = msg.content;
    bubble.appendChild(msgText);
  } else {
    bubble.textContent = msg.content;
  }

  bubble.addEventListener('dblclick', () => setReplyTarget(msg));

  const bubbleWrap = document.createElement('div');
  bubbleWrap.className = 'msg-bubble-wrap';
  bubbleWrap.append(bubble, createReplyActionButton(msg));

  const metaRow = document.createElement('div');
  metaRow.className = 'msg-meta-row';

  const time = document.createElement('span');
  time.className = 'msg-time';
  time.textContent = formatShortTime(msg.createdAt);
  metaRow.appendChild(time);

  if (!isGroup && isMine) {
    const receipt = createReceiptSpan(msg.status || 'SENT');
    state.outgoingReceiptEls.set(msg.id, receipt);
    metaRow.appendChild(receipt);
  }

  row.append(bubbleWrap, metaRow);
  if (insertBeforeEl) {
    elements.chatMessages.insertBefore(row, insertBeforeEl);
  } else {
    elements.chatMessages.appendChild(row);
  }
  return true;
}

function appendMessageElement(msg, options = {}) {
  return renderMessageRow(msg, { ...options, isGroup: false });
}

function syncOlderMessagesControl(isGroup) {
  let wrap = elements.chatMessages.querySelector('.chat-load-older-wrap');
  if (!state.hasMoreOlder || state.oldestMessageId <= 0) {
    if (wrap) wrap.remove();
    return;
  }
  if (!wrap) {
    wrap = document.createElement('div');
    wrap.className = 'chat-load-older-wrap';
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'btn btn-outline btn-xs';
    btn.textContent = 'Load older messages';
    btn.addEventListener('click', () => {
      if (state.isLoadingOlder || state.oldestMessageId <= 0) return;
      if (isGroup && state.activeGroupId) {
        loadGroupMessages(state.activeGroupId, { beforeId: state.oldestMessageId });
      } else if (!isGroup && state.activeFriendId) {
        loadMessages(state.activeFriendId, { beforeId: state.oldestMessageId });
      }
    });
    wrap.appendChild(btn);
    elements.chatMessages.prepend(wrap);
  }
  const btn = wrap.querySelector('button');
  if (btn) {
    btn.disabled = state.isLoadingOlder;
    btn.textContent = state.isLoadingOlder ? 'Loading…' : 'Load older messages';
  }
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

function upsertChatCache(cacheMap, chatId, incomingMessages = [], meta = {}, { reset = false } = {}) {
  if (!chatId) return;
  const prev = !reset ? cacheMap.get(chatId) : null;
  const byId = new Map();
  if (prev?.messages) {
    for (const msg of prev.messages) {
      byId.set(msg.id, msg);
    }
  }
  for (const msg of incomingMessages) {
    byId.set(msg.id, msg);
  }
  const merged = Array.from(byId.values()).sort((a, b) => a.id - b.id);
  const capped = merged.length > 250 ? merged.slice(merged.length - 250) : merged;
  cacheMap.set(chatId, {
    ...(prev || {}),
    ...meta,
    messages: capped,
  });
}

function renderCachedConversation(cacheEntry, { isGroup = false, emptyText = '' } = {}) {
  resetActiveMessagesState();
  const messages = cacheEntry?.messages || [];
  state.hasMoreOlder = Boolean(cacheEntry?.hasMoreOlder);

  if (messages.length === 0) {
    if (emptyText) {
      const empty = document.createElement('p');
      empty.className = 'chat-day-empty';
      empty.textContent = emptyText;
      elements.chatMessages.appendChild(empty);
    }
    return;
  }

  for (const msg of messages) {
    renderMessageRow(msg, { isGroup });
  }
  syncOlderMessagesControl(isGroup);
  if (!isGroup) {
    syncOutgoingReceipts(cacheEntry?.deliveredUpToId || 0, cacheEntry?.readUpToId || 0);
  }
  scrollChatToBottom();
}

function formatTypingNamesLabel(users = [], { concise = false } = {}) {
  if (!users || users.length === 0) return '';
  if (users.length === 1) {
    const user = users[0];
    const display = concise ? `@${user.username}` : user.fullName || `@${user.username}`;
    return `${display} is typing…`;
  }
  if (concise) {
    return `${users.length} people are typing…`;
  }
  const firstName = (u) => (u.fullName || u.username || '').trim().split(/\s+/)[0] || `@${u.username}`;
  if (users.length === 2) {
    return `${firstName(users[0])} and ${firstName(users[1])} are typing…`;
  }
  const extra = users.length - 2;
  return `${firstName(users[0])}, ${firstName(users[1])} and ${extra} other${extra === 1 ? '' : 's'} are typing…`;
}

function syncChatTypingUi() {
  if (state.activeFriendId && state.activeFriend) {
    if (state.activePeerTyping) {
      elements.chatPeerHandle.textContent = 'typing…';
      elements.chatPeerHandle.classList.add('is-typing');
      elements.chatTypingText.textContent = `${state.activeFriend.fullName} is typing…`;
      elements.chatTypingBar.hidden = false;
    } else {
      elements.chatPeerHandle.textContent = `@${state.activeFriend.username}`;
      elements.chatPeerHandle.classList.remove('is-typing');
      elements.chatTypingBar.hidden = true;
      elements.chatTypingText.textContent = '';
    }
    return;
  }

  if (state.activeGroupId && state.activeGroup) {
    const group = state.activeGroup;
    const isAdmin = group.myRole === 'ADMIN';
    const participantLabel = `${group.memberCount} participant${group.memberCount === 1 ? '' : 's'}`;
    const users = state.activeGroupTypingUsers || [];
    if (users.length > 0) {
      elements.chatPeerHandle.textContent = formatTypingNamesLabel(users, { concise: true });
      elements.chatPeerHandle.classList.add('is-typing');
      elements.chatTypingText.textContent = formatTypingNamesLabel(users, { concise: false });
      elements.chatTypingBar.hidden = false;
    } else {
      elements.chatPeerHandle.textContent = `${participantLabel} · ${isAdmin ? 'Admin' : 'Participant'}`;
      elements.chatPeerHandle.classList.remove('is-typing');
      elements.chatTypingBar.hidden = true;
      elements.chatTypingText.textContent = '';
    }
    return;
  }

  elements.chatPeerHandle.classList.remove('is-typing');
  elements.chatTypingBar.hidden = true;
  elements.chatTypingText.textContent = '';
}

function getCurrentTypingTarget() {
  if (state.activeGroupId) {
    if (elements.chatComposeForm.hidden) return null;
    return { kind: 'group', id: state.activeGroupId };
  }
  if (state.activeFriendId) {
    return { kind: 'friend', id: state.activeFriendId };
  }
  return null;
}

function sendTypingSignal(target, typing, { keepalive = false } = {}) {
  if (!target?.id || !state.user?.username) return;
  const url =
    target.kind === 'group'
      ? `/api/groups/${target.id}/typing`
      : `/api/chats/${target.id}/typing`;
  fetch(url, {
    method: 'POST',
    credentials: 'same-origin',
    keepalive,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ typing: Boolean(typing) }),
  }).catch(() => {
    // Ephemeral typing notifications degrade silently on transient errors.
  });
}

function stopActiveTyping({ keepalive = false, sendNetwork = true } = {}) {
  clearTimeout(state.typingStopTimer);
  state.typingStopTimer = null;
  const previous = state.activeTypingTarget;
  state.activeTypingTarget = null;
  state.lastTypingSentAt = 0;
  if (sendNetwork && previous) {
    sendTypingSignal(previous, false, { keepalive });
  }
}

function handleChatComposerInput() {
  const target = getCurrentTypingTarget();
  if (!target) {
    stopActiveTyping();
    return;
  }

  const hasText = elements.chatInput.value.trim().length > 0;
  if (!hasText) {
    stopActiveTyping();
    return;
  }

  const now = Date.now();
  const sameTarget =
    state.activeTypingTarget &&
    state.activeTypingTarget.kind === target.kind &&
    state.activeTypingTarget.id === target.id;
  if (!sameTarget && state.activeTypingTarget) {
    sendTypingSignal(state.activeTypingTarget, false);
  }
  if (!sameTarget || now - state.lastTypingSentAt >= 1800) {
    state.activeTypingTarget = target;
    state.lastTypingSentAt = now;
    sendTypingSignal(target, true);
  }

  clearTimeout(state.typingStopTimer);
  state.typingStopTimer = setTimeout(() => {
    stopActiveTyping();
  }, 2200);
}

async function loadMessages(friendId, { incremental = false, beforeId = null } = {}) {
  if (!friendId || state.activeFriendId !== friendId) return;
  const isOlderLoad = Number.isFinite(beforeId) && beforeId > 0;
  const isFullLoad = !incremental && !isOlderLoad;
  if (incremental && state.messagesInFlight) return;

  if (incremental) {
    state.messagesInFlight = true;
  }
  if (isOlderLoad) {
    state.isLoadingOlder = true;
    syncOlderMessagesControl(false);
  }

  let controller = null;
  if (isFullLoad) {
    if (state.chatFetchController) {
      state.chatFetchController.abort();
    }
    controller = new AbortController();
    state.chatFetchController = controller;
  }

  let query = '';
  if (isOlderLoad) {
    query = `?beforeId=${beforeId}`;
  } else if (incremental && state.lastMessageId > 0) {
    query = `?afterId=${state.lastMessageId}`;
  }

  let res;
  try {
    res = await apiRequest(`/api/chats/${friendId}/messages${query}`, {
      method: 'GET',
      ...(controller ? { signal: controller.signal } : {}),
    });
  } catch (err) {
    if (err?.name === 'AbortError') return;
    if (isFullLoad && state.activeFriendId === friendId) {
      resetActiveMessagesState({ loadingText: 'Could not load messages. Waiting to retry…' });
    }
    return;
  } finally {
    if (isOlderLoad) {
      state.isLoadingOlder = false;
    }
    if (incremental) {
      state.messagesInFlight = false;
    }
    if (controller && state.chatFetchController === controller) {
      state.chatFetchController = null;
    }
  }
  const { ok, status, data } = res;

  if (status === 401) {
    showGuestState();
    return;
  }
  if (state.activeFriendId !== friendId) return;
  if (!ok || !data) {
    if (isOlderLoad) syncOlderMessagesControl(false);
    else if (isFullLoad) {
      resetActiveMessagesState({ loadingText: 'Could not load messages.' });
    }
    return;
  }

  state.activePeerTyping = Boolean(data.peerTyping);
  if (data.peerStatus && state.activeFriend) {
    state.activeFriend = { ...state.activeFriend, status: data.peerStatus };
  }
  syncActivePeerPresenceUi(data.peerStatus || state.activeFriend?.status);
  syncChatTypingUi();

  const messages = data.messages || [];
  const shouldScroll = isFullLoad ? true : incremental && isNearBottom(elements.chatMessages);

  if (isFullLoad) {
    resetActiveMessagesState();
    state.hasMoreOlder = Boolean(data.hasMoreOlder);
    upsertChatCache(
      state.friendChatCache,
      friendId,
      messages,
      {
        deliveredUpToId: data.deliveredUpToId || 0,
        readUpToId: data.readUpToId || 0,
        hasMoreOlder: Boolean(data.hasMoreOlder),
      },
      { reset: true }
    );

    if (messages.length === 0) {
      const empty = document.createElement('p');
      empty.className = 'chat-day-empty';
      empty.textContent = 'You are connected. Send the first message below.';
      elements.chatMessages.appendChild(empty);
      return;
    }
  } else if (isOlderLoad) {
    state.hasMoreOlder = Boolean(data.hasMoreOlder);
    upsertChatCache(state.friendChatCache, friendId, messages, {
      hasMoreOlder: Boolean(data.hasMoreOlder),
    });
  } else if (messages.length > 0 || state.friendChatCache.has(friendId)) {
    upsertChatCache(state.friendChatCache, friendId, messages, {
      deliveredUpToId: data.deliveredUpToId || 0,
      readUpToId: data.readUpToId || 0,
    });
  }

  const prevScrollHeight = elements.chatMessages.scrollHeight;
  const prevScrollTop = elements.chatMessages.scrollTop;
  const anchorEl = isOlderLoad ? elements.chatMessages.querySelector('.msg-row') : null;

  let added = false;
  let hasNewIncoming = false;
  let newestIncomingUnreadId = 0;
  for (const msg of messages) {
    if (appendMessageElement(msg, { insertBeforeEl: anchorEl })) {
      added = true;
      if (incremental && msg.senderId !== state.user?.id) {
        hasNewIncoming = true;
      }
    }
    if (msg.senderId !== state.user?.id && !msg.readAt && msg.id > newestIncomingUnreadId) {
      newestIncomingUnreadId = msg.id;
    }
  }

  if (!incremental || isOlderLoad) {
    syncOlderMessagesControl(false);
  }

  if (!isOlderLoad && messages.length > 0) {
    const newest = messages[messages.length - 1];
    state.lastSeenFriendMsgKey.set(
      friendId,
      buildMessageActivityKey(newest.createdAt, newest.senderId, newest.content)
    );
  }

  syncOutgoingReceipts(data.deliveredUpToId || 0, data.readUpToId || 0);

  if (isOlderLoad) {
    const heightDelta = elements.chatMessages.scrollHeight - prevScrollHeight;
    elements.chatMessages.scrollTop = prevScrollTop + heightDelta;
  } else if (added && shouldScroll) {
    scrollChatToBottom();
  }

  if (hasNewIncoming) {
    playNotificationSound('incoming');
  }

  if (newestIncomingUnreadId > 0 && document.visibilityState === 'visible') {
    await markConversationRead(friendId, newestIncomingUnreadId);
  }
}

function openChatWithFriend(friend) {
  if (state.activeFriendId === friend.id && !state.activeGroupId) {
    elements.workspaceShell.classList.add('has-active-chat');
    elements.chatInput.focus();
    return;
  }

  stopActiveTyping();
  if (state.chatFetchController) {
    state.chatFetchController.abort();
    state.chatFetchController = null;
  }
  state.messagesInFlight = false;

  state.activeGroupId = null;
  state.activeGroup = null;
  state.activeGroupTypingUsers = [];
  state.activeFriendId = friend.id;
  state.activeFriend = friend;
  const overviewItem = (state.overview.friends || []).find((i) => i.friend?.id === friend.id);
  state.activePeerTyping = Boolean(overviewItem?.peerTyping);
  clearReplyTarget();

  elements.chatEmptyState.hidden = true;
  elements.chatActive.hidden = false;
  elements.chatActive.classList.remove('is-compose-locked');
  elements.workspaceShell.classList.add('has-active-chat');

  elements.chatPeerAvatar.classList.remove('is-group');
  elements.chatPeerAvatar.textContent = getInitials(friend.firstName, friend.lastName);
  elements.chatPeerName.textContent = friend.fullName;
  syncActivePeerPresenceUi(friend.status || overviewItem?.friend?.status || 'OFFLINE');
  elements.groupInfoBtn.hidden = true;
  elements.chatRestrictionBanner.hidden = true;
  elements.bannerAllowMessagingBtn.hidden = true;
  elements.chatLockedBar.hidden = true;
  elements.chatComposeForm.hidden = false;
  elements.chatInput.placeholder = `Message @${friend.username}…`;
  syncChatTypingUi();

  const cached = state.friendChatCache.get(friend.id);
  if (cached) {
    renderCachedConversation(cached, {
      isGroup: false,
      emptyText: 'You are connected. Send the first message below.',
    });
  } else {
    resetActiveMessagesState({ loadingText: 'Loading messages…' });
  }

  renderOverview();
  renderGroups();
  loadMessages(friend.id, { incremental: Boolean(cached) });
  startMessagePolling();
  elements.chatInput.focus();
}

function showGroupInfoFeedback(message) {
  clearTimeout(state.groupFeedbackTimer);
  elements.groupInfoFeedback.textContent = message;
  elements.groupInfoFeedback.hidden = false;
  state.groupFeedbackTimer = setTimeout(() => {
    elements.groupInfoFeedback.hidden = true;
    elements.groupInfoFeedback.textContent = '';
  }, 3500);
}

function handleRemovedFromActiveGroup(message) {
  const prevGroupId = state.activeGroupId;
  const wasActive = Boolean(prevGroupId);
  if (prevGroupId) {
    state.groupChatCache.delete(prevGroupId);
  }
  stopActiveTyping();
  if (state.chatFetchController) {
    state.chatFetchController.abort();
    state.chatFetchController = null;
  }
  state.messagesInFlight = false;
  state.activeGroupId = null;
  state.activeGroup = null;
  state.activeGroupDetail = null;
  state.activeGroupTypingUsers = [];
  state.pendingResetToken = null;
  state.pendingResetEmail = '';
  state.hasInitializedFriendBaseline = false;
  state.hasInitializedGroupBaseline = false;
  state.lastSeenFriendMsgKey.clear();
  state.lastSeenGroupMsgKey.clear();
  resetActiveMessagesState();
  clearReplyTarget();
  syncChatTypingUi();
  clearInterval(state.messageTimer);
  state.messageTimer = null;

  closeGroupInfoModal();
  if (wasActive) {
    elements.chatActive.hidden = true;
    elements.chatEmptyState.hidden = false;
    elements.workspaceShell.classList.remove('has-active-chat');
    if (message) showWorkspaceFeedback(message);
  }
  renderGroups();
}

function renderGroups() {
  const groups = state.groups || [];
  elements.groupsCount.textContent = String(groups.length);
  elements.groupsList.textContent = '';
  elements.groupsEmpty.hidden = groups.length > 0;

  for (const group of groups) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = `friend-item${state.activeGroupId === group.id ? ' is-selected' : ''}`;
    btn.addEventListener('click', () => openChatWithGroup(group));

    const avatar = document.createElement('div');
    avatar.className = 'avatar-circle is-group';
    avatar.textContent = getGroupInitials(group.name);

    const meta = document.createElement('div');
    meta.className = 'friend-meta';

    const top = document.createElement('div');
    top.className = 'friend-top';

    const name = document.createElement('span');
    name.className = 'friend-name';
    name.textContent = group.name;

    const time = document.createElement('span');
    time.className = 'friend-time';
    time.textContent = formatShortTime(group.lastMessageAt || group.createdAt);

    top.append(name, time);

    const preview = document.createElement('p');
    preview.className = 'friend-preview';
    const previewText = document.createElement('span');
    previewText.className = 'friend-preview-text';

    if (group.typingUsers && group.typingUsers.length > 0) {
      previewText.classList.add('is-typing-preview');
      previewText.textContent = formatTypingNamesLabel(group.typingUsers, { concise: true });
    } else if (group.lastMessage) {
      const senderPrefix =
        group.lastMessageSenderId === state.user?.id
          ? 'You'
          : `@${group.lastMessageSenderUsername}`;
      previewText.textContent = `${senderPrefix}: ${group.lastMessage}`;
    } else {
      const participantLabel = `${group.memberCount} participant${group.memberCount === 1 ? '' : 's'}`;
      const lockSuffix = group.messagingAllowed ? '' : ' · Admins only';
      previewText.textContent = `${participantLabel}${lockSuffix}`;
    }

    preview.appendChild(previewText);
    meta.append(top, preview);
    btn.append(avatar, meta);
    elements.groupsList.appendChild(btn);
  }
}

async function loadGroups() {
  if (!state.user?.username || state.groupsInFlight) return;
  state.groupsInFlight = true;
  try {
    const { ok, status, data } = await apiRequest('/api/groups', { method: 'GET' });
    if (status === 401) {
      showGuestState();
      return;
    }
    if (!ok || !data) return;

    const groups = data.groups || [];
    let hasNewIncoming = false;
    for (const group of groups) {
      const key = buildMessageActivityKey(
        group.lastMessageAt,
        group.lastMessageSenderId,
        group.lastMessage
      );
      const prevKey = state.lastSeenGroupMsgKey.get(group.id) || '';
      state.lastSeenGroupMsgKey.set(group.id, key);

      if (
        state.hasInitializedGroupBaseline &&
        key &&
        key !== prevKey &&
        group.lastMessageSenderId !== state.user?.id &&
        group.id !== state.activeGroupId
      ) {
        hasNewIncoming = true;
      }
    }
    state.hasInitializedGroupBaseline = true;

    state.groups = groups;
    renderGroups();

    if (hasNewIncoming) {
      playNotificationSound('incoming');
    }

    if (state.activeGroupId) {
      const updated = state.groups.find((g) => g.id === state.activeGroupId);
      if (!updated) {
        handleRemovedFromActiveGroup('You are no longer a participant in that group.');
        return;
      }
      state.activeGroup = updated;
      state.activeGroupTypingUsers = updated.typingUsers || [];
      syncActiveGroupHeaderAndComposer();
      if (!elements.groupInfoModal.hidden) {
        loadGroupDetail(state.activeGroupId);
      }
    }
  } catch {
    // Ignore transient network errors; next poll retries automatically.
  } finally {
    state.groupsInFlight = false;
  }
}

function syncActiveGroupHeaderAndComposer() {
  const group = state.activeGroup;
  if (!group) return;

  const isAdmin = group.myRole === 'ADMIN';

  elements.chatPeerAvatar.classList.add('is-group');
  elements.chatPeerAvatar.textContent = getGroupInitials(group.name);
  if (elements.chatPeerPresence) {
    elements.chatPeerPresence.hidden = true;
  }
  elements.chatPeerName.textContent = group.name;
  elements.chatStatusPill.textContent = group.messagingAllowed ? 'EVERYONE' : 'ADMINS ONLY';
  elements.groupInfoBtn.hidden = false;

  if (group.messagingAllowed) {
    elements.chatActive.classList.remove('is-compose-locked');
    elements.chatRestrictionBanner.hidden = true;
    elements.bannerAllowMessagingBtn.hidden = true;
    elements.chatLockedBar.hidden = true;
    elements.chatComposeForm.hidden = false;
    elements.chatInput.placeholder = `Message ${group.name}…`;
  } else if (isAdmin) {
    elements.chatActive.classList.remove('is-compose-locked');
    elements.chatRestrictionBanner.hidden = false;
    elements.chatRestrictionText.textContent =
      'Messaging restricted · Only admins can send messages.';
    elements.bannerAllowMessagingBtn.hidden = false;
    elements.chatLockedBar.hidden = true;
    elements.chatComposeForm.hidden = false;
    elements.chatInput.placeholder = `Message ${group.name} (admins only)…`;
  } else {
    elements.chatActive.classList.add('is-compose-locked');
    stopActiveTyping();
    clearReplyTarget();
    elements.chatRestrictionBanner.hidden = true;
    elements.bannerAllowMessagingBtn.hidden = true;
    elements.chatComposeForm.hidden = true;
    elements.chatLockedBar.hidden = false;
    elements.chatLockedText.textContent = 'Only group admins can send messages right now.';
  }

  syncChatTypingUi();
}

function appendGroupMessageElement(msg, options = {}) {
  return renderMessageRow(msg, { ...options, isGroup: true });
}

async function loadGroupMessages(groupId, { incremental = false, beforeId = null } = {}) {
  if (!groupId || state.activeGroupId !== groupId) return;
  const isOlderLoad = Number.isFinite(beforeId) && beforeId > 0;
  const isFullLoad = !incremental && !isOlderLoad;
  if (incremental && state.messagesInFlight) return;

  if (incremental) {
    state.messagesInFlight = true;
  }
  if (isOlderLoad) {
    state.isLoadingOlder = true;
    syncOlderMessagesControl(true);
  }

  let controller = null;
  if (isFullLoad) {
    if (state.chatFetchController) {
      state.chatFetchController.abort();
    }
    controller = new AbortController();
    state.chatFetchController = controller;
  }

  let query = '';
  if (isOlderLoad) {
    query = `?beforeId=${beforeId}`;
  } else if (incremental && state.lastMessageId > 0) {
    query = `?afterId=${state.lastMessageId}`;
  }

  let res;
  try {
    res = await apiRequest(`/api/groups/${groupId}/messages${query}`, {
      method: 'GET',
      ...(controller ? { signal: controller.signal } : {}),
    });
  } catch (err) {
    if (err?.name === 'AbortError') return;
    if (isFullLoad && state.activeGroupId === groupId) {
      resetActiveMessagesState({ loadingText: 'Could not load messages. Waiting to retry…' });
    }
    return;
  } finally {
    if (isOlderLoad) {
      state.isLoadingOlder = false;
    }
    if (incremental) {
      state.messagesInFlight = false;
    }
    if (controller && state.chatFetchController === controller) {
      state.chatFetchController = null;
    }
  }
  const { ok, status, data } = res;

  if (status === 401) {
    showGuestState();
    return;
  }
  if (state.activeGroupId !== groupId) return;
  if (status === 403 || status === 404) {
    handleRemovedFromActiveGroup(data?.error || 'You are no longer a participant in that group.');
    loadGroups();
    return;
  }
  if (!ok || !data) {
    if (isOlderLoad) syncOlderMessagesControl(true);
    else if (isFullLoad) {
      resetActiveMessagesState({ loadingText: 'Could not load messages.' });
    }
    return;
  }

  state.activeGroupTypingUsers = data.typingUsers || [];
  if (state.activeGroup) {
    state.activeGroup = {
      ...state.activeGroup,
      messagingAllowed: data.messagingAllowed,
      myRole: data.myRole,
      memberCount: data.memberCount,
    };
    syncActiveGroupHeaderAndComposer();
  } else {
    syncChatTypingUi();
  }

  const messages = data.messages || [];
  const shouldScroll = isFullLoad ? true : incremental && isNearBottom(elements.chatMessages);

  if (isFullLoad) {
    resetActiveMessagesState();
    state.hasMoreOlder = Boolean(data.hasMoreOlder);
    upsertChatCache(
      state.groupChatCache,
      groupId,
      messages,
      {
        messagingAllowed: data.messagingAllowed,
        myRole: data.myRole,
        memberCount: data.memberCount,
        hasMoreOlder: Boolean(data.hasMoreOlder),
      },
      { reset: true }
    );

    if (messages.length === 0) {
      const empty = document.createElement('p');
      empty.className = 'chat-day-empty';
      empty.textContent = 'Group created. Start the conversation below.';
      elements.chatMessages.appendChild(empty);
      return;
    }
  } else if (isOlderLoad) {
    state.hasMoreOlder = Boolean(data.hasMoreOlder);
    upsertChatCache(state.groupChatCache, groupId, messages, {
      messagingAllowed: data.messagingAllowed,
      myRole: data.myRole,
      memberCount: data.memberCount,
      hasMoreOlder: Boolean(data.hasMoreOlder),
    });
  } else if (messages.length > 0 || state.groupChatCache.has(groupId)) {
    upsertChatCache(state.groupChatCache, groupId, messages, {
      messagingAllowed: data.messagingAllowed,
      myRole: data.myRole,
      memberCount: data.memberCount,
    });
  }

  const prevScrollHeight = elements.chatMessages.scrollHeight;
  const prevScrollTop = elements.chatMessages.scrollTop;
  const anchorEl = isOlderLoad ? elements.chatMessages.querySelector('.msg-row') : null;

  let added = false;
  let hasNewIncoming = false;
  for (const msg of messages) {
    if (appendGroupMessageElement(msg, { insertBeforeEl: anchorEl })) {
      added = true;
      if (incremental && msg.senderId !== state.user?.id) {
        hasNewIncoming = true;
      }
    }
  }

  if (!incremental || isOlderLoad) {
    syncOlderMessagesControl(true);
  }

  if (!isOlderLoad && messages.length > 0) {
    const newest = messages[messages.length - 1];
    state.lastSeenGroupMsgKey.set(
      groupId,
      buildMessageActivityKey(newest.createdAt, newest.senderId, newest.content)
    );
  }

  if (isOlderLoad) {
    const heightDelta = elements.chatMessages.scrollHeight - prevScrollHeight;
    elements.chatMessages.scrollTop = prevScrollTop + heightDelta;
  } else if (added && shouldScroll) {
    scrollChatToBottom();
  }

  if (hasNewIncoming) {
    playNotificationSound('incoming');
  }
}

function openChatWithGroup(group) {
  if (state.activeGroupId === group.id && !state.activeFriendId) {
    elements.workspaceShell.classList.add('has-active-chat');
    if (!elements.chatComposeForm.hidden) {
      elements.chatInput.focus();
    }
    return;
  }

  stopActiveTyping();
  if (state.chatFetchController) {
    state.chatFetchController.abort();
    state.chatFetchController = null;
  }
  state.messagesInFlight = false;

  state.activeFriendId = null;
  state.activeFriend = null;
  state.activePeerTyping = false;
  state.activeGroupId = group.id;
  state.activeGroup = { ...group };
  state.activeGroupTypingUsers = group.typingUsers || [];
  clearReplyTarget();

  elements.chatEmptyState.hidden = true;
  elements.chatActive.hidden = false;
  elements.workspaceShell.classList.add('has-active-chat');

  syncActiveGroupHeaderAndComposer();

  const cached = state.groupChatCache.get(group.id);
  if (cached) {
    renderCachedConversation(cached, {
      isGroup: true,
      emptyText: 'Group created. Start the conversation below.',
    });
  } else {
    resetActiveMessagesState({ loadingText: 'Loading messages…' });
  }

  renderOverview();
  renderGroups();
  loadGroupMessages(group.id, { incremental: Boolean(cached) });
  startMessagePolling();
  if (!elements.chatComposeForm.hidden) {
    elements.chatInput.focus();
  }
}

function closeActiveChatMobile() {
  stopActiveTyping();
  if (state.chatFetchController) {
    state.chatFetchController.abort();
    state.chatFetchController = null;
  }
  state.messagesInFlight = false;
  state.activeFriendId = null;
  state.activeFriend = null;
  state.activePeerTyping = false;
  state.activeGroupId = null;
  state.activeGroup = null;
  state.activeGroupTypingUsers = [];
  clearReplyTarget();
  syncChatTypingUi();
  clearInterval(state.messageTimer);
  state.messageTimer = null;
  elements.workspaceShell.classList.remove('has-active-chat');
  renderOverview();
  renderGroups();
}

function updateCreateGroupSelectedCount() {
  const checked = elements.createGroupFriendsList.querySelectorAll(
    'input[type="checkbox"]:checked'
  ).length;
  elements.createGroupSelectedCount.textContent = `${checked} selected`;
}

async function openCreateGroupModal() {
  clearFormFeedback(createGroupFieldMap, elements.createGroupAlert);
  elements.createGroupForm.reset();
  elements.createGroupFriendsList.textContent = '';

  if (state.overview.friends.length === 0) {
    await loadOverview();
  }

  const friends = state.overview.friends || [];
  elements.createGroupFriendsEmpty.hidden = friends.length > 0;

  for (const item of friends) {
    const friend = item.friend;
    const label = document.createElement('label');
    label.className = 'picker-item';

    const checkbox = document.createElement('input');
    checkbox.type = 'checkbox';
    checkbox.className = 'picker-check';
    checkbox.value = String(friend.id);
    checkbox.addEventListener('change', updateCreateGroupSelectedCount);

    const info = document.createElement('div');
    info.className = 'person-info';

    const name = document.createElement('p');
    name.className = 'person-name';
    name.textContent = friend.fullName;

    const handle = document.createElement('p');
    handle.className = 'person-handle';
    handle.textContent = `@${friend.username}`;

    info.append(name, handle);
    label.append(checkbox, info);
    elements.createGroupFriendsList.appendChild(label);
  }

  updateCreateGroupSelectedCount();
  elements.createGroupModal.hidden = false;
  elements.createGroupName.focus();
}

function closeCreateGroupModal() {
  elements.createGroupModal.hidden = true;
  clearFormFeedback(createGroupFieldMap, elements.createGroupAlert);
}

function normalizeAndValidateGroupName(rawName) {
  const name = rawName.trim().replace(/\s+/g, ' ');
  if (!name) return { name, error: 'Group name is required.' };
  if (name.length > 80) {
    return { name, error: 'Group name must be 80 characters or fewer.' };
  }
  return { name, error: null };
}

async function handleCreateGroupSubmit(event) {
  event.preventDefault();
  clearFormFeedback(createGroupFieldMap, elements.createGroupAlert);

  const { name, error } = normalizeAndValidateGroupName(elements.createGroupName.value);
  if (error) {
    applyFieldErrors(createGroupFieldMap, { name: error });
    elements.createGroupName.focus();
    return;
  }

  const memberIds = Array.from(
    elements.createGroupFriendsList.querySelectorAll('input[type="checkbox"]:checked')
  ).map((input) => Number(input.value));

  setSubmitting(elements.createGroupSubmitBtn, true, 'Create group', 'Creating…');
  try {
    const { ok, status, data } = await apiRequest('/api/groups', {
      method: 'POST',
      body: JSON.stringify({ name, memberIds }),
    });

    if (status === 401) {
      closeCreateGroupModal();
      showGuestState();
      return;
    }

    if (!ok || !data?.group) {
      if (data?.errors) applyFieldErrors(createGroupFieldMap, data.errors);
      showAlert(elements.createGroupAlert, data?.error || 'Could not create group.');
      return;
    }

    closeCreateGroupModal();
    setSidebarTab('groups');
    await loadGroups();
    openChatWithGroup(data.group);
    showWorkspaceFeedback(`Group "${data.group.name}" created. You are the admin.`);
  } catch {
    showAlert(elements.createGroupAlert, 'Network error. Please try again.');
  } finally {
    setSubmitting(elements.createGroupSubmitBtn, false, 'Create group', 'Creating…');
  }
}

function closeGroupInfoModal() {
  elements.groupInfoModal.hidden = true;
  elements.groupInfoAlert.hidden = true;
  elements.groupInfoAlert.textContent = '';
  elements.groupInfoFeedback.hidden = true;
  elements.groupInfoFeedback.textContent = '';
  clearFormFeedback(renameGroupFieldMap, elements.groupInfoAlert);
  elements.groupRenameForm.reset();
  state.activeGroupDetail = null;
}

function applyUpdatedGroupDetail(detail) {
  state.activeGroupDetail = detail;
  if (state.activeGroupId === detail.id) {
    state.activeGroup = {
      ...(state.activeGroup || {}),
      id: detail.id,
      name: detail.name,
      createdById: detail.createdById,
      messagingAllowed: detail.messagingAllowed,
      myRole: detail.myRole,
      memberCount: detail.memberCount,
    };
    syncActiveGroupHeaderAndComposer();
  }
  renderGroupInfoModal(detail);
  loadGroups();
}

function renderGroupInfoModal(detail) {
  const isAdmin = detail.myRole === 'ADMIN';
  elements.groupInfoRoleTag.textContent = isAdmin ? 'GROUP · ADMIN' : 'GROUP · PARTICIPANT';
  elements.groupInfoTitle.textContent = detail.name;
  elements.groupMembersCount.textContent = String(detail.memberCount);

  elements.groupRenameSection.hidden = !isAdmin;
  if (isAdmin && document.activeElement !== elements.groupRenameInput) {
    elements.groupRenameInput.value = detail.name || '';
  }

  elements.groupMessagingStatusText.textContent = detail.messagingAllowed
    ? 'All participants can send messages.'
    : 'Messaging is restricted to admins only.';

  elements.groupToggleMessagingBtn.hidden = !isAdmin;
  elements.groupToggleMessagingBtn.textContent = detail.messagingAllowed
    ? 'Revoke messaging'
    : 'Allow messaging';

  // Add friends section (admin only)
  elements.groupAddSection.hidden = !isAdmin;
  elements.groupAddFriendsList.textContent = '';
  if (isAdmin) {
    const existingMemberIds = new Set((detail.members || []).map((m) => m.userId));
    const availableFriends = (state.overview.friends || [])
      .map((item) => item.friend)
      .filter((friend) => !existingMemberIds.has(friend.id));

    elements.groupAddFriendsEmpty.hidden = availableFriends.length > 0;
    for (const friend of availableFriends) {
      const row = createPersonRow(friend, [
        createActionBtn('Add', 'btn-primary', () => addFriendToGroup(detail.id, friend)),
      ]);
      elements.groupAddFriendsList.appendChild(row);
    }
  }

  // Participants list
  elements.groupMembersList.textContent = '';
  for (const member of detail.members || []) {
    const badgesAndActions = [];
    if (member.creator) {
      const creatorBadge = document.createElement('span');
      creatorBadge.className = 'role-tag role-tag-admin';
      creatorBadge.textContent = 'CREATOR · ADMIN';
      badgesAndActions.push(creatorBadge);
    } else if (member.role === 'ADMIN') {
      const adminBadge = document.createElement('span');
      adminBadge.className = 'role-tag role-tag-admin';
      adminBadge.textContent = 'ADMIN';
      badgesAndActions.push(adminBadge);
    }

    if (member.userId === state.user?.id) {
      const youTag = document.createElement('span');
      youTag.className = 'muted-tag';
      youTag.textContent = 'You';
      badgesAndActions.push(youTag);
    } else if (isAdmin) {
      if (member.role !== 'ADMIN') {
        badgesAndActions.push(
          createActionBtn('Make admin', 'btn-outline', () =>
            promoteGroupMember(detail.id, member)
          )
        );
      } else if (!member.creator) {
        badgesAndActions.push(
          createActionBtn('Remove admin', 'btn-outline', () =>
            demoteGroupMember(detail.id, member)
          )
        );
      }
      if (!member.creator) {
        badgesAndActions.push(
          createActionBtn('Remove', 'btn-outline', () =>
            removeGroupMember(detail.id, member)
          )
        );
      }
    }

    const row = createPersonRow(member, badgesAndActions);
    elements.groupMembersList.appendChild(row);
  }
}

async function loadGroupDetail(groupId) {
  if (!groupId) return;
  const { ok, status, data } = await apiRequest(`/api/groups/${groupId}`, { method: 'GET' });
  if (status === 401) {
    closeGroupInfoModal();
    showGuestState();
    return;
  }
  if (status === 403 || status === 404) {
    handleRemovedFromActiveGroup(data?.error || 'You are no longer a participant in that group.');
    loadGroups();
    return;
  }
  if (!ok || !data?.group) {
    showAlert(elements.groupInfoAlert, data?.error || 'Could not load group details.');
    return;
  }
  state.activeGroupDetail = data.group;
  renderGroupInfoModal(data.group);
}

async function openGroupInfoModal() {
  if (!state.activeGroupId) return;
  clearFormFeedback(renameGroupFieldMap, elements.groupInfoAlert);
  elements.groupInfoFeedback.hidden = true;
  elements.groupInfoFeedback.textContent = '';
  elements.groupInfoModal.hidden = false;
  await Promise.all([loadOverview(), loadGroupDetail(state.activeGroupId)]);
}

async function handleRenameGroupSubmit(event) {
  event.preventDefault();
  const groupId = state.activeGroupDetail?.id || state.activeGroupId;
  if (!groupId) return;

  clearFormFeedback(renameGroupFieldMap, elements.groupInfoAlert);
  const { name, error } = normalizeAndValidateGroupName(elements.groupRenameInput.value);
  if (error) {
    applyFieldErrors(renameGroupFieldMap, { name: error });
    elements.groupRenameInput.focus();
    return;
  }

  setSubmitting(elements.groupRenameSubmitBtn, true, 'Rename', 'Saving…');
  try {
    const { ok, status, data } = await apiRequest(`/api/groups/${groupId}/name`, {
      method: 'PUT',
      body: JSON.stringify({ name }),
    });
    if (status === 401) {
      closeGroupInfoModal();
      showGuestState();
      return;
    }
    if (!ok || !data?.group) {
      if (data?.errors) applyFieldErrors(renameGroupFieldMap, data.errors);
      showAlert(elements.groupInfoAlert, data?.error || 'Could not rename group.');
      return;
    }

    elements.groupRenameInput.value = data.group.name;
    showGroupInfoFeedback(`Group renamed to "${data.group.name}".`);
    applyUpdatedGroupDetail(data.group);
  } catch {
    showAlert(elements.groupInfoAlert, 'Network error while renaming group.');
  } finally {
    setSubmitting(elements.groupRenameSubmitBtn, false, 'Rename', 'Saving…');
  }
}

async function handleToggleGroupMessaging(groupId, nextAllowed) {
  if (!groupId) return;
  elements.groupInfoAlert.hidden = true;
  elements.groupToggleMessagingBtn.disabled = true;
  elements.bannerAllowMessagingBtn.disabled = true;
  try {
    const { ok, status, data } = await apiRequest(`/api/groups/${groupId}/messaging`, {
      method: 'PUT',
      body: JSON.stringify({ messagingAllowed: nextAllowed }),
    });
    if (status === 401) {
      closeGroupInfoModal();
      showGuestState();
      return;
    }
    if (!ok || !data?.group) {
      const msg = data?.error || 'Could not update messaging setting.';
      if (!elements.groupInfoModal.hidden) showAlert(elements.groupInfoAlert, msg);
      else showWorkspaceFeedback(msg);
      return;
    }

    const statusMsg = data.group.messagingAllowed
      ? 'Messaging enabled for all participants.'
      : 'Messaging restricted to admins only.';
    if (!elements.groupInfoModal.hidden) {
      showGroupInfoFeedback(statusMsg);
    } else {
      showWorkspaceFeedback(statusMsg);
    }
    applyUpdatedGroupDetail(data.group);
  } catch {
    const msg = 'Network error while updating messaging setting.';
    if (!elements.groupInfoModal.hidden) showAlert(elements.groupInfoAlert, msg);
    else showWorkspaceFeedback(msg);
  } finally {
    elements.groupToggleMessagingBtn.disabled = false;
    elements.bannerAllowMessagingBtn.disabled = false;
  }
}

async function runGroupMemberAction({
  url,
  method,
  body,
  errorFallback,
  networkError,
  successMessage,
}) {
  elements.groupInfoAlert.hidden = true;
  try {
    const options = body !== undefined ? { method, body: JSON.stringify(body) } : { method };
    const { ok, status, data } = await apiRequest(url, options);
    if (status === 401) {
      closeGroupInfoModal();
      showGuestState();
      return;
    }
    if (!ok || !data?.group) {
      showAlert(elements.groupInfoAlert, data?.error || errorFallback);
      return;
    }
    showGroupInfoFeedback(successMessage);
    applyUpdatedGroupDetail(data.group);
  } catch {
    showAlert(elements.groupInfoAlert, networkError);
  }
}

function addFriendToGroup(groupId, friend) {
  return runGroupMemberAction({
    url: `/api/groups/${groupId}/members`,
    method: 'POST',
    body: { userIds: [friend.id] },
    errorFallback: 'Could not add participant.',
    networkError: 'Network error while adding participant.',
    successMessage: `Added @${friend.username} to the group.`,
  });
}

function promoteGroupMember(groupId, member) {
  return runGroupMemberAction({
    url: `/api/groups/${groupId}/members/${member.userId}/promote`,
    method: 'POST',
    errorFallback: 'Could not make participant admin.',
    networkError: 'Network error while promoting participant.',
    successMessage: `@${member.username} is now an admin.`,
  });
}

function demoteGroupMember(groupId, member) {
  return runGroupMemberAction({
    url: `/api/groups/${groupId}/members/${member.userId}/demote`,
    method: 'POST',
    errorFallback: 'Could not remove admin access.',
    networkError: 'Network error while removing admin access.',
    successMessage: `Removed admin access from @${member.username}.`,
  });
}

function removeGroupMember(groupId, member) {
  return runGroupMemberAction({
    url: `/api/groups/${groupId}/members/${member.userId}`,
    method: 'DELETE',
    errorFallback: 'Could not remove participant.',
    networkError: 'Network error while removing participant.',
    successMessage: `Removed @${member.username} from the group.`,
  });
}

async function handleSendMessage(event) {
  event.preventDefault();
  const content = elements.chatInput.value.trim();
  if (!content) return;
  const replyToMessageId = state.replyTarget?.id || null;
  const payload = replyToMessageId ? { content, replyToMessageId } : { content };
  recordUserActivity();

  if (state.activeGroupId) {
    const groupId = state.activeGroupId;
    elements.chatSendBtn.disabled = true;
    try {
      const { ok, status, data } = await apiRequest(`/api/groups/${groupId}/messages`, {
        method: 'POST',
        body: JSON.stringify(payload),
      });

      if (status === 401) {
        showGuestState();
        return;
      }
      if (!ok || !data?.message) {
        showWorkspaceFeedback(data?.error || 'Could not send group message.');
        if (status === 403 || status === 404) {
          loadGroupMessages(groupId, { incremental: true });
          loadGroups();
        }
        return;
      }

      elements.chatInput.value = '';
      stopActiveTyping({ sendNetwork: false });
      clearReplyTarget();
      upsertChatCache(state.groupChatCache, groupId, [data.message]);
      state.lastSeenGroupMsgKey.set(
        groupId,
        buildMessageActivityKey(
          data.message.createdAt,
          data.message.senderId,
          data.message.content
        )
      );
      if (state.activeGroupId === groupId) {
        appendGroupMessageElement(data.message);
        scrollChatToBottom();
      }
      playNotificationSound('outgoing');
      loadGroups();
    } catch {
      showWorkspaceFeedback('Network error while sending message.');
    } finally {
      elements.chatSendBtn.disabled = false;
      if (!elements.chatComposeForm.hidden) {
        elements.chatInput.focus();
      }
    }
    return;
  }

  const friendId = state.activeFriendId;
  if (!friendId) return;

  elements.chatSendBtn.disabled = true;
  try {
    const { ok, status, data } = await apiRequest(`/api/chats/${friendId}/messages`, {
      method: 'POST',
      body: JSON.stringify(payload),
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
    stopActiveTyping({ sendNetwork: false });
    clearReplyTarget();
    upsertChatCache(state.friendChatCache, friendId, [data.message]);
    state.lastSeenFriendMsgKey.set(
      friendId,
      buildMessageActivityKey(data.message.createdAt, data.message.senderId, data.message.content)
    );
    if (state.activeFriendId === friendId) {
      appendMessageElement(data.message);
      scrollChatToBottom();
    }
    playNotificationSound('outgoing');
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
  loadGroups();
  state.overviewTimer = setInterval(() => {
    if (document.visibilityState === 'visible' && state.user?.username) {
      loadOverview();
      loadGroups();
    }
  }, 2500);
}

function startMessagePolling() {
  clearInterval(state.messageTimer);
  state.messageTimer = setInterval(() => {
    if (document.visibilityState !== 'visible') return;
    if (state.activeGroupId) {
      loadGroupMessages(state.activeGroupId, { incremental: true });
    } else if (state.activeFriendId) {
      loadMessages(state.activeFriendId, { incremental: true });
    }
  }, 900);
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
  elements.forgotNewPassword.addEventListener('input', () =>
    updateStrengthMeterFor(
      elements.forgotNewPassword,
      elements.forgotStrengthBars,
      elements.forgotStrengthLabel
    )
  );
  elements.accountNewPassword.addEventListener('input', () =>
    updateStrengthMeterFor(
      elements.accountNewPassword,
      elements.accountStrengthBars,
      elements.accountStrengthLabel
    )
  );
  elements.registerForm.addEventListener('submit', handleRegisterSubmit);
  elements.loginForm.addEventListener('submit', handleLoginSubmit);
  elements.forgotPasswordBtn.addEventListener('click', () =>
    setAuthMode('forgot', { focusField: true })
  );
  elements.forgotBackToLogin.addEventListener('click', () =>
    setAuthMode('login', { focusField: true })
  );
  elements.forgotResetBackLogin.addEventListener('click', () =>
    setAuthMode('login', { focusField: true })
  );
  elements.forgotUseOtherEmail.addEventListener('click', () =>
    setAuthMode('forgot', { focusField: true })
  );
  elements.forgotEmailForm.addEventListener('submit', handleForgotEmailSubmit);
  elements.forgotResetForm.addEventListener('submit', handleForgotResetSubmit);
  elements.usernameForm.addEventListener('submit', handleUsernameSubmit);
  elements.logoutButton.addEventListener('click', handleLogout);
  elements.headerLogoutBtn.addEventListener('click', handleLogout);
  elements.headerProfileBtn.addEventListener('click', openProfileModal);
  elements.tabAccountProfile.addEventListener('click', () =>
    setAccountModalTab('profile', { focusField: true })
  );
  elements.tabAccountPassword.addEventListener('click', () =>
    setAccountModalTab('password', { focusField: true })
  );
  elements.profileCloseBtn.addEventListener('click', closeProfileModal);
  elements.profileCancelBtn.addEventListener('click', closeProfileModal);
  elements.accountPasswordCancelBtn.addEventListener('click', closeProfileModal);
  elements.profileModal.addEventListener('click', (event) => {
    if (event.target === elements.profileModal) {
      closeProfileModal();
    }
  });
  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape') {
      if (!elements.groupInfoModal.hidden) {
        closeGroupInfoModal();
      } else if (!elements.createGroupModal.hidden) {
        closeCreateGroupModal();
      } else if (!elements.profileModal.hidden) {
        closeProfileModal();
      } else if (state.replyTarget) {
        clearReplyTarget();
      }
    }
  });
  elements.profileForm.addEventListener('submit', handleProfileSubmit);
  elements.accountPasswordForm.addEventListener('submit', handleAccountPasswordSubmit);

  elements.tabFriends.addEventListener('click', () => setSidebarTab('friends'));
  elements.tabGroups.addEventListener('click', () => setSidebarTab('groups'));
  elements.tabRequests.addEventListener('click', () => setSidebarTab('requests'));
  elements.newGroupBtn.addEventListener('click', openCreateGroupModal);
  elements.emptyNewGroupBtn.addEventListener('click', openCreateGroupModal);
  elements.createGroupCloseBtn.addEventListener('click', closeCreateGroupModal);
  elements.createGroupCancelBtn.addEventListener('click', closeCreateGroupModal);
  elements.createGroupModal.addEventListener('click', (event) => {
    if (event.target === elements.createGroupModal) {
      closeCreateGroupModal();
    }
  });
  elements.createGroupForm.addEventListener('submit', handleCreateGroupSubmit);

  elements.groupInfoBtn.addEventListener('click', openGroupInfoModal);
  elements.groupInfoCloseBtn.addEventListener('click', closeGroupInfoModal);
  elements.groupInfoModal.addEventListener('click', (event) => {
    if (event.target === elements.groupInfoModal) {
      closeGroupInfoModal();
    }
  });
  elements.groupRenameForm.addEventListener('submit', handleRenameGroupSubmit);
  elements.groupToggleMessagingBtn.addEventListener('click', () => {
    if (!state.activeGroupDetail) return;
    handleToggleGroupMessaging(
      state.activeGroupDetail.id,
      !state.activeGroupDetail.messagingAllowed
    );
  });
  elements.bannerAllowMessagingBtn.addEventListener('click', () => {
    if (!state.activeGroupId) return;
    handleToggleGroupMessaging(state.activeGroupId, true);
  });

  elements.friendSearchInput.addEventListener('input', () => {
    clearTimeout(state.searchTimer);
    elements.friendSearchClear.hidden = elements.friendSearchInput.value.length === 0;
    state.searchTimer = setTimeout(performSearch, 200);
  });
  elements.friendSearchClear.addEventListener('click', clearSearch);
  elements.chatBackBtn.addEventListener('click', closeActiveChatMobile);
  elements.chatReplyCancelBtn.addEventListener('click', clearReplyTarget);
  elements.chatInput.addEventListener('input', handleChatComposerInput);
  elements.chatComposeForm.addEventListener('submit', handleSendMessage);

  document.addEventListener('pointerdown', () => {
    unlockNotificationAudio();
    recordUserActivity();
  }, { passive: true });
  document.addEventListener('keydown', () => {
    unlockNotificationAudio();
    recordUserActivity();
  }, { passive: true });
  document.addEventListener(
    'mousemove',
    () => {
      const now = Date.now();
      if (now - state.lastMouseActivityAt >= 3000) {
        state.lastMouseActivityAt = now;
        recordUserActivity();
      }
    },
    { passive: true }
  );
  window.addEventListener('focus', () => recordUserActivity({ forceSend: true }));
  configureAmbientAudioSession();

  window.addEventListener('pagehide', () => {
    stopActiveTyping({ keepalive: true });
    setOwnPresenceAway({ keepalive: true });
  });

  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'hidden') {
      stopActiveTyping({ keepalive: true });
      setOwnPresenceAway({ keepalive: true });
    } else if (document.visibilityState === 'visible' && state.user?.username) {
      recordUserActivity({ forceSend: true });
      loadOverview();
      loadGroups();
      if (state.activeGroupId) {
        loadGroupMessages(state.activeGroupId, { incremental: true });
      } else if (state.activeFriendId) {
        loadMessages(state.activeFriendId, { incremental: true });
        markConversationRead(state.activeFriendId);
      }
    }
  });

  wirePasswordToggles();
  wireClearOnInput(registerFieldMap, elements.registerAlert);
  wireClearOnInput(loginFieldMap, elements.loginAlert);
  wireClearOnInput(forgotEmailFieldMap, elements.forgotEmailAlert);
  wireClearOnInput(forgotResetFieldMap, elements.forgotResetAlert);
  wireClearOnInput(usernameFieldMap, elements.usernameAlert);
  wireClearOnInput(profileFieldMap, elements.profileAlert);
  wireClearOnInput(accountPasswordFieldMap, elements.accountPasswordAlert);
  wireClearOnInput(createGroupFieldMap, elements.createGroupAlert);
  wireClearOnInput(renameGroupFieldMap, elements.groupInfoAlert);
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
