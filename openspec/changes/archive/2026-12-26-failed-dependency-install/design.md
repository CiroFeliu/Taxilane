# Design

## Context

- `DependencyFolders.creating` records a folder while a provider creates it, and settles the record with `complete = !resuming || succeeded(result)`. A first attempt is therefore always settled as complete. The change that added it (`2026-12-24-herdr-app-sync-records`) gives no reason for that exception.
- Reproduced with tests on the code before the fix. Node is affected by any failed install that leaves `node_modules`. Python and CocoaPods delete what a failed first attempt left, so they are only affected when that deletion fails.
- Node's clone from the base passes a success check that is always true, so a failed clone that can't be deleted is also taken as present when no install follows it.

## Goals / Non-Goals

**Goals:** a failed creation that leaves a folder is tried again, for the three providers, with one rule in one place.

**Non-Goals:**
- Changing what happens after a killed or cancelled install.
- Retrying automatically. The next provisioning does it; the Herdr app sync still doesn't retry a provisioning that failed.
- Finding the partial folders earlier versions already recorded as complete: nothing tells them apart.

## Decisions

**A creation is complete when it succeeded, or when it left no folder.** Success alone isn't enough: after a failed clone of `Pods` the user is told to run `pod install`, and a record left behind would make the next provisioning delete the `Pods` they just installed and clone it again. With no folder there is nothing to distrust, and the next provisioning creates it anyway. Each provider therefore removes what a failed attempt left before the record is settled, not after.

Discarded: deleting the partial folder after a failed install. It throws away what the package manager can reuse, can fail (which is the Python and CocoaPods case), and goes against the rule of not deleting a folder that isn't replaced right away.

**A clone that returns nothing counts as failed.** Node's clone step passes a real success check instead of one that is always true.

**The barrier is a test per provider**, "a failed first install doesn't count as present", plus the same case in `DependencyFoldersTest`.

## Risks / Trade-offs

- [The user repairs by hand a folder a failed install left] → The next provisioning installs once more, or says it is needed when the configuration isn't approved, since Taxilane can't tell the folder is complete. This is already so for interrupted installs. `npm ci` empties `node_modules` before installing, so if that install fails too, the repaired folder is lost. Telling a repaired folder apart would need the time of the failed attempt in the record and a comparison with the package manager's install marker, which bun doesn't have; it is left out of this fix.
- [An install that always fails runs on every provisioning] → It is reported each time, which is what the user needs to know.
