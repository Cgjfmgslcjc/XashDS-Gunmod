package com.xashds.gunmod;

import android.net.Uri;
import android.os.Environment;
import android.provider.DocumentsContract;

import java.io.File;
import java.io.IOException;

/**
 * Converts the supported Android ExternalStorageProvider tree URI into a real
 * filesystem path. GoldSrc's stdio VFS cannot consume a content:// URI.
 *
 * Cloud/document providers are deliberately rejected instead of passing an
 * unusable URI to native code.
 */
final class StoragePathResolver {
    static final class GamePath {
        final String baseDirectory;
        final String gameDirectory;

        GamePath(String baseDirectory, String gameDirectory) {
            this.baseDirectory = baseDirectory;
            this.gameDirectory = gameDirectory;
        }
    }

    private StoragePathResolver() {
    }

    static GamePath resolve(Uri treeUri, String relativeGameFolder)
            throws IOException {
        if (treeUri == null) throw new IOException("未选择游戏资源目录");

        if (!"com.android.externalstorage.documents".equals(treeUri.getAuthority())) {
            throw new IOException("当前只支持 Android 内置存储或 SD 卡目录；云盘等文档提供商暂不支持原生访问");
        }

        String documentId;
        try {
            documentId = DocumentsContract.getTreeDocumentId(treeUri);
        } catch (RuntimeException e) {
            throw new IOException("无法解析所选目录授权", e);
        }

        int separator = documentId.indexOf(':');
        if (separator <= 0) throw new IOException("无法识别存储卷标识");

        String volumeId = documentId.substring(0, separator);
        String relativeRoot = documentId.substring(separator + 1);
        File volumeRoot = "primary".equalsIgnoreCase(volumeId)
                ? Environment.getExternalStorageDirectory()
                : new File("/storage", volumeId);

        File treeRoot = new File(volumeRoot, relativeRoot).getCanonicalFile();
        if (!treeRoot.isDirectory()) throw new IOException("所选资源目录不存在或无法访问：" + treeRoot);

        String relative = relativeGameFolder == null ? "" : relativeGameFolder.trim();
        relative = relative.replace('\\', '/');
        while (relative.startsWith("/")) relative = relative.substring(1);

        File gameRoot;
        File baseRoot;
        String gameDirectory;
        if (relative.isEmpty()) {
            if (treeRoot.equals(volumeRoot.getCanonicalFile())) {
                throw new IOException("已选择存储卷根目录；请在目录浏览器中选择具体的游戏文件夹");
            }
            gameRoot = treeRoot;
            baseRoot = treeRoot.getParentFile();
            gameDirectory = treeRoot.getName();
        } else {
            gameRoot = new File(treeRoot, relative).getCanonicalFile();
            String rootPrefix = treeRoot.getPath() + File.separator;
            if (!gameRoot.getPath().equals(treeRoot.getPath())
                    && !gameRoot.getPath().startsWith(rootPrefix)) {
                throw new IOException("游戏目录不能跳出已授权目录");
            }
            baseRoot = treeRoot;
            gameDirectory = relative;
        }

        if (baseRoot == null || !baseRoot.isDirectory()) {
            throw new IOException("无法确定游戏资源根目录");
        }
        if (!gameRoot.isDirectory()) {
            throw new IOException("游戏子目录不存在：" + gameRoot);
        }

        return new GamePath(baseRoot.getCanonicalPath(), gameDirectory);
    }
}
