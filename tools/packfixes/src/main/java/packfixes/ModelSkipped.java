package packfixes;

import net.minecraftforge.client.model.ModelLoaderRegistry;

/** Tells VintageFix to look for the model where items keep theirs. No stack trace: nobody reads it. */
public class ModelSkipped extends ModelLoaderRegistry.LoaderException {
    public ModelSkipped(String message) {
        super(message);
    }

    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }
}
