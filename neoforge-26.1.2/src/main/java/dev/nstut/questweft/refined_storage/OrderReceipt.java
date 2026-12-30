package dev.nstut.questweft.refined_storage;

/** Per-instance replay guard. Persisted completed tasks return no changes when stepped again. */
public interface OrderReceipt {
    boolean questweft$reportedOrder();
}
