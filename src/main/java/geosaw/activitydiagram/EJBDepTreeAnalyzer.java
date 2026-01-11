package geosaw.activitydiagram;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.*;
import com.intellij.psi.search.searches.ClassInheritorsSearch;
import com.intellij.util.concurrency.AppExecutorUtil;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;


@RequiredArgsConstructor
public class EJBDepTreeAnalyzer {

    public interface Appender {
        void append(Integer depth, String text);
        void setText(String text);
    }

    public interface Config {
        String getPackages();
        Integer getMaxDepth();
    }

    private final Disposable mainWindow;
    private final Config config;
    private final Appender appender;

    public void analyzeDependencies(PsiClass startClass) {
        Project project = startClass.getProject();

        appender.setText("Analyzing Root: " + startClass.getName()+ "\n");

        SmartPsiElementPointer<PsiClass> classPointer =
                SmartPointerManager.getInstance(project).createSmartPsiElementPointer(startClass);

        ReadAction.nonBlocking(() -> {
                    PsiClass safeClass = classPointer.getElement();
                    if (safeClass == null) return;

                    buildTreeRecursive(safeClass, 0);
                })
                .inSmartMode(project)
                .expireWith(mainWindow) // 'this' is now a Disposable
                .submit(AppExecutorUtil.getAppExecutorService());
    }

    private void buildTreeRecursive(PsiClass currentClass, int depth) {
        if (depth > config.getMaxDepth()) return;

        List<String> allowedPackages = Arrays.stream(config.getPackages().split("\n"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());

        appender.append(depth, "-> " + currentClass.getName() + "\n");

        for (PsiField field : currentClass.getFields()) {
            if (field.hasAnnotation("jakarta.ejb.EJB")) {
                PsiType type = field.getType();
                if (type instanceof PsiClassType classType) {
                    PsiClass dependency = classType.resolve();

                    if (dependency != null) {
                        if (dependency.isInterface()) {
                            Collection<PsiClass> implementations = ClassInheritorsSearch.search(dependency).findAll();
                            boolean notFound = true;
                            for (PsiClass impl : implementations) {
                                notFound = false;
                                if (isInScope(impl, allowedPackages)) {
                                    buildTreeRecursive(impl, depth + 1);
                                }
                            }
                            if(notFound) {
                                appender.append(depth, "  (No implementations found)\n");
                            }
                        } else {
                            if (isInScope(dependency, allowedPackages)) {
                                buildTreeRecursive(dependency, depth + 1);
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean isInScope(PsiClass psiClass, List<String> allowedPackages) {
        if (allowedPackages.isEmpty()) return true;

        String qName = psiClass.getQualifiedName();
        if (qName == null) return false;

        for (String pkg : allowedPackages) {
            if (qName.startsWith(pkg)) return true;
        }
        return false;
    }

}
