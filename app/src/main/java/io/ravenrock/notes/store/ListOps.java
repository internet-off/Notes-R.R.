package io.ravenrock.notes.store;

import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.model.Branch;

public final class ListOps {
    private ListOps() {
    }

    public static <T> boolean canMove(List<T> list, int index, int delta) {
        int next = index + delta;
        return index >= 0 && index < list.size() && next >= 0 && next < list.size();
    }

    public static <T> boolean move(List<T> list, int index, int delta) {
        if (!canMove(list, index, delta)) {
            return false;
        }
        T item = list.remove(index);
        list.add(index + delta, item);
        return true;
    }

    public static List<Branch> branchesForSection(List<Branch> all, String sectionId) {
        List<Branch> pinned = new ArrayList<Branch>();
        List<Branch> regular = new ArrayList<Branch>();
        for (int i = 0; i < all.size(); i++) {
            Branch b = all.get(i);
            if (sectionId.equals(b.sectionId)) {
                if (b.pinned) {
                    pinned.add(b);
                } else {
                    regular.add(b);
                }
            }
        }
        pinned.addAll(regular);
        return pinned;
    }

    public static boolean canMoveBranch(List<Branch> all, Branch target, int delta) {
        return findPeerIndex(all, target, delta) >= 0;
    }

    public static boolean moveBranch(List<Branch> all, Branch target, int delta) {
        int peerIdx = findPeerIndex(all, target, delta);
        int curIdx = all.indexOf(target);
        if (curIdx < 0 || peerIdx < 0) {
            return false;
        }
        Branch peer = all.get(peerIdx);
        all.set(curIdx, peer);
        all.set(peerIdx, target);
        return true;
    }

    public static void togglePin(List<Branch> all, Branch target) {
        all.remove(target);
        target.pinned = !target.pinned;
        all.add(target);
    }

    public static void moveBranchToSection(List<Branch> all, Branch target, String newSectionId) {
        all.remove(target);
        target.sectionId = newSectionId;
        all.add(target);
    }

    private static int findPeerIndex(List<Branch> all, Branch target, int delta) {
        int cur = all.indexOf(target);
        if (cur < 0 || delta == 0) {
            return -1;
        }
        int step = delta < 0 ? -1 : 1;
        for (int i = cur + step; i >= 0 && i < all.size(); i += step) {
            Branch b = all.get(i);
            if (target.sectionId.equals(b.sectionId) && target.pinned == b.pinned) {
                return i;
            }
        }
        return -1;
    }
}
