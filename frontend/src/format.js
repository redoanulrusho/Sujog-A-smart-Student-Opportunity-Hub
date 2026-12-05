export const TYPE_LABEL = {
  SCHOLARSHIP: 'Scholarship',
  INTERNSHIP: 'Internship',
  FELLOWSHIP: 'Fellowship',
  OPEN_SOURCE: 'Open source',
};

export const LEVEL_LABEL = {
  HIGHER_SECONDARY: 'Higher secondary',
  UNDERGRADUATE: 'Undergraduate',
  MASTERS: "Master's",
  DOCTORAL: 'Doctoral',
};

export const STATUS_LABEL = {
  SAVED: 'Saved',
  PLANNING: 'Planning',
  APPLIED: 'Applied',
  INTERVIEW: 'Interview',
  ACCEPTED: 'Accepted',
  DECLINED: 'Declined',
};

export const MODERATION_LABEL = {
  SUBMITTED: 'Submitted',
  VERIFIED: 'Verified',
  PUBLISHED: 'Published',
  EXPIRED: 'Expired',
};

export const ACTION_LABEL = { VERIFY: 'Verify', PUBLISH: 'Publish', EXPIRE: 'Reject or close' };

const dateFmt = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });

export function formatDate(iso) {
  if (!iso) return '';
  const [y, m, d] = String(iso).slice(0, 10).split('-').map(Number);
  return dateFmt.format(new Date(y, m - 1, d));
}

export function deadlineText(daysLeft) {
  if (daysLeft === null || daysLeft === undefined) return 'Rolling';
  if (daysLeft < 0) return 'Closed';
  if (daysLeft === 0) return 'Closes today';
  if (daysLeft === 1) return 'Closes tomorrow';
  return `${daysLeft} days left`;
}

export function urgency(daysLeft) {
  if (daysLeft === null || daysLeft === undefined) return 'calm';
  if (daysLeft <= 3) return 'urgent';
  if (daysLeft <= 10) return 'soon';
  return 'calm';
}

export function splitList(text) {
  return String(text || '')
    .split(/[,\n،]/)
    .map((s) => s.trim())
    .filter(Boolean);
}

export function timeAgo(iso) {
  const mins = Math.max(0, Math.round((Date.now() - new Date(iso).getTime()) / 60000));
  if (mins < 1) return 'just now';
  if (mins < 60) return `${mins} min ago`;
  const hours = Math.round(mins / 60);
  if (hours < 24) return `${hours} h ago`;
  return `${Math.round(hours / 24)} d ago`;
}
