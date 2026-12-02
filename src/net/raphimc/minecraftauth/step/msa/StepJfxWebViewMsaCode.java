package net.raphimc.minecraftauth.step.msa;

import java.util.function.Consumer;
import javax.swing.JFrame;
import net.lenni0451.commons.httpclient.HttpClient;
import net.raphimc.minecraftauth.step.AbstractStep.ApplicationDetails;
import net.raphimc.minecraftauth.step.AbstractStep.InitialInput;
import net.raphimc.minecraftauth.util.logging.ILogger;

/**
 * JavaFX WebView based Microsoft login step.
 *
 * The original class embedded a JavaFX WebView, which this Android build does not
 * ship. The public shape (constructor and callback holder) is preserved so the
 * reflective lookup in MinecraftAuth keeps working; executing the step reports a
 * clear error and callers should use the local web server or device code flow.
 */
public class StepJfxWebViewMsaCode extends MsaCodeStep<StepJfxWebViewMsaCode.JavaFxWebView> {
   private final int timeout;

   public StepJfxWebViewMsaCode(ApplicationDetails applicationDetails, int timeout) {
      super(applicationDetails);
      this.timeout = timeout;
   }

   @Override
   protected MsaCodeStep.MsaCode execute(ILogger logger, HttpClient httpClient, StepJfxWebViewMsaCode.JavaFxWebView javaFxWebView) throws Exception {
      throw new UnsupportedOperationException("JavaFX WebView is not available in this build (timeout=" + this.timeout + "ms); use StepLocalWebServerMsaCode or the device code flow instead.");
   }

   public static final class JavaFxWebView extends InitialInput {
      private final Consumer<JFrame> openCallback;
      private final Consumer<JFrame> closeCallback;

      public JavaFxWebView() {
         this(window -> window.setVisible(true), JFrame::dispose);
      }

      public JavaFxWebView(Consumer<JFrame> openCallback, Consumer<JFrame> closeCallback) {
         this.openCallback = openCallback;
         this.closeCallback = closeCallback;
      }

      public Consumer<JFrame> getOpenCallback() {
         return this.openCallback;
      }

      public Consumer<JFrame> getCloseCallback() {
         return this.closeCallback;
      }

      @Override
      public String toString() {
         return "StepJfxWebViewMsaCode.JavaFxWebView(openCallback=" + this.getOpenCallback() + ", closeCallback=" + this.getCloseCallback() + ")";
      }

      @Override
      public boolean equals(Object o) {
         if (o == this) {
            return true;
         } else if (!(o instanceof StepJfxWebViewMsaCode.JavaFxWebView)) {
            return false;
         }

         StepJfxWebViewMsaCode.JavaFxWebView other = (StepJfxWebViewMsaCode.JavaFxWebView)o;
         Object this$openCallback = this.getOpenCallback();
         Object other$openCallback = other.getOpenCallback();
         if (this$openCallback == null ? other$openCallback != null : !this$openCallback.equals(other$openCallback)) {
            return false;
         }

         Object this$closeCallback = this.getCloseCallback();
         Object other$closeCallback = other.getCloseCallback();
         return this$closeCallback == null ? other$closeCallback == null : this$closeCallback.equals(other$closeCallback);
      }

      @Override
      public int hashCode() {
         int result = 1;
         Object $openCallback = this.getOpenCallback();
         result = result * 59 + ($openCallback == null ? 43 : $openCallback.hashCode());
         Object $closeCallback = this.getCloseCallback();
         return result * 59 + ($closeCallback == null ? 43 : $closeCallback.hashCode());
      }
   }
}
