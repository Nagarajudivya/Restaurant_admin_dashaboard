// OrderStatus.java decides what is allowed. This file only chooses which buttons to offer.

export const statusLabels = {
  NEW: 'New',
  ACCEPTED: 'Accepted',
  PREPARING: 'Preparing',
  READY: 'Ready',
  SERVED: 'Served',
  COMPLETED: 'Completed',
  REJECTED: 'Rejected',
  CANCELLED: 'Cancelled',
}

export const ACTIVE_STATUSES = ['NEW', 'ACCEPTED', 'PREPARING', 'READY', 'SERVED']

export const nextStep = {
  NEW: { status: 'ACCEPTED', label: 'Accept' },
  ACCEPTED: { status: 'PREPARING', label: 'Start preparing' },
  PREPARING: { status: 'READY', label: 'Mark ready' },
  READY: { status: 'SERVED', label: 'Mark served' },
  SERVED: { status: 'COMPLETED', label: 'Paid, complete' },
}

export const refusal = {
  NEW: { status: 'REJECTED', label: 'Reject' },
  ACCEPTED: { status: 'CANCELLED', label: 'Cancel order' },
  PREPARING: { status: 'CANCELLED', label: 'Cancel order' },
}
