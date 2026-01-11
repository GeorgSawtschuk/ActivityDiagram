package geosaw.activitydiagram;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowManager;
import org.jetbrains.annotations.NotNull;

public class BuildAction extends AnAction {
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        PsiElement element = e.getData(CommonDataKeys.PSI_ELEMENT);
        if (element instanceof PsiClass psiClass) {
            ToolWindow toolWindow = ToolWindowManager.getInstance(e.getProject()).getToolWindow("GeosawToolWindow");
            if (toolWindow != null) {
                toolWindow.show(() -> {
                    // Logic to pass psiClass to your ToolWindow UI
                });
            }
        }
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        // Only show if a Java class is selected
        PsiElement element = e.getData(CommonDataKeys.PSI_ELEMENT);
        e.getPresentation().setEnabledAndVisible(element instanceof PsiClass);
    }
}
