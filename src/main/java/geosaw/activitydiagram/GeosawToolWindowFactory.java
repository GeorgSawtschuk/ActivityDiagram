package geosaw.activitydiagram;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.fileEditor.FileEditorManagerEvent;
import com.intellij.openapi.fileEditor.FileEditorManagerListener;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.PsiManager;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBPanel;
import com.intellij.ui.components.JBTextArea;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentFactory;
import com.intellij.util.messages.MessageBusConnection;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import java.awt.*;

public class GeosawToolWindowFactory implements ToolWindowFactory {

    @Override
    public boolean shouldBeAvailable(@NotNull Project project) {
        return true;
    }

    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        GeosawToolWindow geosawToolWindow = new GeosawToolWindow();
        ContentFactory contentFactory = ContentFactory.getInstance();
        Content content = contentFactory.createContent(geosawToolWindow, null, false);
        
        content.setDisposer(geosawToolWindow);
        
        toolWindow.getContentManager().addContent(content);

        MessageBusConnection connection = project.getMessageBus().connect(geosawToolWindow);
        connection.subscribe(FileEditorManagerListener.FILE_EDITOR_MANAGER, new FileEditorManagerListener() {
            @Override
            public void selectionChanged(@NotNull FileEditorManagerEvent event) {
                VirtualFile newFile = event.getNewFile();
                if (newFile != null) {
                    PsiFile psiFile = PsiManager.getInstance(project).findFile(newFile);
                    if (psiFile instanceof PsiJavaFile javaFile) {
                        PsiClass[] classes = javaFile.getClasses();
                        if (classes.length > 0) {
                            if (toolWindow.isVisible()) {
                                geosawToolWindow.analyzeDependencies(classes[0]);
                            }
                        }
                    }
                }
            }
        });
    }

    public static class GeosawToolWindow extends JBPanel<GeosawToolWindow> implements Disposable {

        private final JTextArea resultArea;
        private final JBTextArea packagesInput;
        private final JSpinner maxDepthSpinner;

        public GeosawToolWindow() {
            super(new BorderLayout());

            JPanel topPanel = new JPanel(new BorderLayout());
            topPanel.setBorder(BorderFactory.createTitledBorder("Search Scope"));

            JBLabel label = new JBLabel("Target Packages (one per line):");
            packagesInput = new JBTextArea(4, 20);
            packagesInput.getEmptyText().setText("E.g. com.example.services");

            topPanel.add(label, BorderLayout.NORTH);
            topPanel.add(new JScrollPane(packagesInput), BorderLayout.CENTER);

            JPanel settingsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            settingsPanel.add(new JBLabel("Max depth:"));
            maxDepthSpinner = new JSpinner(new SpinnerNumberModel(10, 1, 100, 1));
            settingsPanel.add(maxDepthSpinner);

            topPanel.add(settingsPanel, BorderLayout.SOUTH);

            resultArea = new JTextArea();
            resultArea.setEditable(false);

            add(topPanel, BorderLayout.NORTH);
            add(new JScrollPane(resultArea), BorderLayout.CENTER);
        }

        @Override
        public void dispose() {
            // Cleanup resources if necessary
        }

        public void analyzeDependencies(PsiClass startClass) {
            // 1. Implement Config to read from UI
            EJBDepTreeAnalyzer.Config config = new EJBDepTreeAnalyzer.Config() {
                @Override
                public String getPackages() {
                    return packagesInput.getText();
                }

                @Override
                public Integer getMaxDepth() {
                    return (Integer) maxDepthSpinner.getValue();
                }
            };

            // 2. Implement Appender to write to UI
            EJBDepTreeAnalyzer.Appender appender = new EJBDepTreeAnalyzer.Appender() {
                @Override
                public void append(Integer depth, String text) {
                    String indent = "  ".repeat(depth);

                    // The analyzer calls this from a background thread, so we must use invokeLater
                    SwingUtilities.invokeLater(() -> resultArea.append(indent + text));
                }

                @Override
                public void setText(String text) {
                    // Called at start of analysis
                    SwingUtilities.invokeLater(() -> resultArea.setText(text));
                }
            };

            // 3. Delegate to the separate Analyzer class
            // 'this' is passed as the Disposable
            new EJBDepTreeAnalyzer(this, config, appender).analyzeDependencies(startClass);
        }
        
        // Removed: buildTreeRecursive and isInScope (now in EJBDependencyTreeAnalyzer)
    }
}