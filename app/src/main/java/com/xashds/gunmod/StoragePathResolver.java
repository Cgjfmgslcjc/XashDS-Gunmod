package com.xashds.gunmod;

import android.net.Uri;
import android.os.Environment;
import android.provider.DocumentsContract;
import java.io.File;
import java.io.IOException;

final class StoragePathResolver {
    static final class GamePath {
        final String baseDirectory, gameDirectory;
        GamePath(String baseDirectory,String gameDirectory){this.baseDirectory=baseDirectory;this.gameDirectory=gameDirectory;}
    }
    private StoragePathResolver(){}

    static GamePath resolve(Uri selectedRoot,String relativeGameFolder)throws IOException {
        if(selectedRoot==null)throw new IOException("未选择游戏资源目录");
        File root;
        if("file".equalsIgnoreCase(selectedRoot.getScheme())) {
            root=new File(selectedRoot.getPath()).getCanonicalFile();
        } else {
            if(!"com.android.externalstorage.documents".equals(selectedRoot.getAuthority()))
                throw new IOException("不支持该文档提供商；请使用内部存储中的游戏文件夹");
            String id;
            try{id=DocumentsContract.getTreeDocumentId(selectedRoot);}catch(RuntimeException e){throw new IOException("无法解析目录授权",e);}
            int sep=id.indexOf(':');if(sep<=0)throw new IOException("无法识别存储卷标识");
            String volume=id.substring(0,sep),rel=id.substring(sep+1);
            File volumeRoot="primary".equalsIgnoreCase(volume)?Environment.getExternalStorageDirectory():new File("/storage",volume);
            root=new File(volumeRoot,rel).getCanonicalFile();
        }
        if(!root.isDirectory())throw new IOException("所选存储根目录不可访问："+root);
        String relative=relativeGameFolder==null?"":relativeGameFolder.trim().replace('\\','/');
        while(relative.startsWith("/"))relative=relative.substring(1);
        File game=relative.isEmpty()?root:new File(root,relative).getCanonicalFile();
        String prefix=root.getPath()+File.separator;
        if(!game.equals(root)&&!game.getPath().startsWith(prefix))throw new IOException("游戏目录不能跳出已授权目录");
        if(!game.isDirectory())throw new IOException("游戏文件夹不存在："+game);
        if(game.equals(root))throw new IOException("请选择具体的游戏文件夹，而不是存储根目录");
        File base=game.getParentFile();if(base==null||!base.isDirectory())throw new IOException("无法确定游戏资源根目录");
        return new GamePath(base.getCanonicalPath(),game.getName());
    }
}
