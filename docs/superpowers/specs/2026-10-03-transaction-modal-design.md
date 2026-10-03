# Transaction Modal Design

**Date:** 2026-10-03  
**Status:** Proposed, awaiting user review

## Goal

Make transaction creation and editing available in a modal so opening a form does
not navigate away from the current page.

## User flow

- The dashboard action, topbar **Tambah** button, and sidebar **Add Transaction**
  item open a blank transaction form in a modal.
- The sidebar item is an action, not a route. Direct visits to `/add` redirect
  to the dashboard and open the modal, so existing bookmarks continue to work.
- The transaction list remains on `/transactions`. Selecting **Edit** opens the
  same modal with that transaction loaded.
- Saving a new or edited transaction refreshes shared transaction and summary
  data, then closes the modal. Failed saves keep the modal and entered values
  visible so the user can correct or retry.
- **Batal**, Escape, or clicking the backdrop closes the modal. Closing an edit
  clears the selected transaction.

## Implementation shape

- Keep `TransactionForm` as the single form used for both create and edit.
- Put modal visibility and selected edit data in the shared Fintrack state so
  actions from the dashboard, layout, and transaction list use the same modal.
- Render one modal at the app layout level. Remove the inline form from the
  transactions page and the standalone form page; preserve `/add` with a
  redirect that opens the modal.
- Preserve existing POST and PUT API contracts and the current success refresh
  behavior.

## Interaction and accessibility

- Use a dialog with `role="dialog"`, `aria-modal="true"`, and a labelled title.
- Keep keyboard focus inside while open, close on Escape, and return focus to the
  trigger when closed.
- Prevent background page scrolling while the dialog is open.
- On narrow screens, make the dialog fit the viewport and allow its content to
  scroll without hiding the submit and cancel actions.

## Out of scope

- Changing transaction fields, validation rules, API payloads, or database
  behavior.
- Changing the transaction list filters or dashboard navigation beyond opening
  the modal from the existing add actions.

## Verification plan

- Confirm add opens from dashboard, topbar, and sidebar without route changes.
- Confirm edit opens the same modal with the selected record populated.
- Confirm success refreshes the list and summaries and closes the modal.
- Confirm a failed save leaves the modal and form values intact.
- Confirm cancel, backdrop, Escape, focus return, and narrow viewport behavior.
