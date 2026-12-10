package net.kdt.pojavlaunch.modloaders.modpacks.api;

import android.app.Activity;
import android.net.Uri;
import android.content.Context;
import android.widget.Toast;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kdt.mcgui.ProgressLayout;

import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.modloaders.modpacks.models.Constants;
import net.kdt.pojavlaunch.modloaders.modpacks.models.ModDetail;
import net.kdt.pojavlaunch.modloaders.modpacks.models.ModItem;
import net.kdt.pojavlaunch.modloaders.modpacks.models.ModrinthIndex;
import net.kdt.pojavlaunch.modloaders.modpacks.models.SearchFilters;
import net.kdt.pojavlaunch.modloaders.modpacks.models.SearchResult;
import net.kdt.pojavlaunch.progresskeeper.DownloaderProgressWrapper;
import net.kdt.pojavlaunch.utils.GsonJsonUtils;
import net.kdt.pojavlaunch.utils.ZipUtils;

import java.io.File;
import java.io.IOException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

public class ModrinthApi implements ModpackApi{
    private final ApiHandler mApiHandler;
    public ModrinthApi(){
        mApiHandler = new ApiHandler("https://api.modrinth.com/v2");
    }

    @Override
    public SearchResult searchMod(SearchFilters searchFilters, SearchResult previousPageResult) {
        ModrinthSearchResult modrinthSearchResult = (ModrinthSearchResult) previousPageResult;

        // Fixes an issue where the offset being equal or greater than total_hits is ignored
        if (modrinthSearchResult != null && modrinthSearchResult.previousOffset >= modrinthSearchResult.totalResultCount) {
            ModrinthSearchResult emptyResult = new ModrinthSearchResult();
            emptyResult.results = new ModItem[0];
            emptyResult.totalResultCount = modrinthSearchResult.totalResultCount;
            emptyResult.previousOffset = modrinthSearchResult.previousOffset;
            return emptyResult;
        }


        // Build the facets filters
        HashMap<String, Object> params = new HashMap<>();
        StringBuilder facetString = new StringBuilder();
        facetString.append("[");
        facetString.append(String.format("[\"project_type:%s\"]", searchFilters.isModpack ? "modpack" : "mod"));
        if(searchFilters.mcVersion != null && !searchFilters.mcVersion.isEmpty())
            facetString.append(String.format(",[\"versions:%s\"]", searchFilters.mcVersion));
        facetString.append("]");
        params.put("facets", facetString.toString());
        params.put("query", searchFilters.name);
        params.put("limit", 50);
        params.put("index", "relevance");
        if(modrinthSearchResult != null)
            params.put("offset", modrinthSearchResult.previousOffset);

        JsonObject response = mApiHandler.get("search", params, JsonObject.class);
        if(response == null) return null;
        JsonArray responseHits = response.getAsJsonArray("hits");
        if(responseHits == null) return null;

        ModItem[] items = new ModItem[responseHits.size()];
        for(int i=0; i<responseHits.size(); ++i){
            JsonObject hit = responseHits.get(i).getAsJsonObject();
            items[i] = new ModItem(
                    Constants.SOURCE_MODRINTH,
                    hit.get("project_type").getAsString().equals("modpack"),
                    hit.get("project_id").getAsString(),
                    hit.get("title").getAsString(),
                    hit.get("description").getAsString(),
                    hit.get("icon_url").getAsString()
            );
        }
        if(modrinthSearchResult == null) modrinthSearchResult = new ModrinthSearchResult();
        modrinthSearchResult.previousOffset += responseHits.size();
        modrinthSearchResult.results = items;
        modrinthSearchResult.totalResultCount = response.get("total_hits").getAsInt();
        return modrinthSearchResult;
    }

    @Override
    public ModDetail getModDetails(ModItem item) {
        fillInMissingModItemData(item);
        JsonArray response = mApiHandler.get(String.format("project/%s/version", item.id), JsonArray.class);
        if(response == null) return null;
        System.out.println(response);
        String[] names = new String[response.size()];
        String[] ids = new String[response.size()];
        String[] mcNames = new String[response.size()];
        String[] urls = new String[response.size()];
        String[] hashes = new String[response.size()];
        ModDetail.Dependencies[][] dependencies = new ModDetail.Dependencies[response.size()][];

        for (int i=0; i<response.size(); ++i) {
            JsonObject version = response.get(i).getAsJsonObject();
            names[i] = version.get("name").getAsString();
            ids[i] = version.get("id").getAsString();
            try {
                JsonArray dependenciesJsonArray = version.getAsJsonArray("dependencies");
                dependencies[i] = new ModDetail.Dependencies[dependenciesJsonArray.size()];
                for (int i1 = 0; i1 < dependenciesJsonArray.size(); ++i1) {
                    JsonObject obj = dependenciesJsonArray.get(i1).getAsJsonObject();
                    dependencies[i][i1] = new ModDetail.Dependencies(
                            GsonJsonUtils.getStringSafe(obj, "project_id"),
                            GsonJsonUtils.getStringSafe(obj, "version_id"),
                            GsonJsonUtils.getStringSafe(obj, "file_name"),
                            GsonJsonUtils.getStringSafe(obj, "dependency_type")
                    );
                }
            } catch (Exception ignored) {}

            mcNames[i] = version.get("game_versions").getAsJsonArray().get(0).getAsString();

            JsonArray files = version.getAsJsonArray("files");
            JsonObject selectedFile = null;

            for (JsonElement fileElement : files) {
                JsonObject candidate = fileElement.getAsJsonObject();
                String filename = GsonJsonUtils.getStringSafe(candidate, "filename");
                if (filename != null && filename.toLowerCase().endsWith(".jar")) {
                    if (candidate.has("primary") && candidate.get("primary").getAsBoolean()) {
                        selectedFile = candidate;
                        break;
                    }
                    if (selectedFile == null) selectedFile = candidate;
                }
            }

            if (selectedFile == null) {
                selectedFile = files.get(0).getAsJsonObject();
            }

            urls[i] = selectedFile.get("url").getAsString();
            JsonObject hashesMap = selectedFile.getAsJsonObject("hashes");
            hashes[i] = hashesMap != null && hashesMap.has("sha1")
                    ? hashesMap.get("sha1").getAsString() : null;
        }

        return new ModDetail(item, names, ids, mcNames, urls, hashes, dependencies);
    }

    private void fillInMissingModItemData(ModItem item) {
        if (!(item.title == null || item.description == null || item.imageUrl == null)) return;
        JsonObject projectResponse = mApiHandler.get(String.format("project/%s", item.id), JsonObject.class);
        if (projectResponse == null) return;
        if (item.title == null) {
            JsonElement title = projectResponse.get("title");
            item.title = title != null ? title.getAsString() : "";
        }
        if (item.description == null) {
            JsonElement description = projectResponse.get("description");
            item.description = description != null ? description.getAsString() : "";
        }
        if (item.imageUrl == null) {
            JsonElement imageUrl = projectResponse.get("icon_url");
            item.imageUrl = imageUrl != null ? imageUrl.getAsString() : null;
        }
    }

    @Override
    public ModLoader installMod(ModDetail modDetail, int selectedVersion) throws IOException {
        if (modDetail.isModpack) {
            return ModpackInstaller.installModpack(modDetail, selectedVersion, this::installMrpack);
        }

        if (selectedVersion < 0 || selectedVersion >= modDetail.versionUrls.length) {
            throw new IOException("Invalid Modrinth version selected");
        }

        File modsDirectory = new File(
                Tools.getGameDirPath(LauncherProfiles.getCurrentProfile()), "mods");

        if (!modsDirectory.exists() && !modsDirectory.mkdirs()) {
            throw new IOException("Could not create Minecraft mods folder");
        }

        java.util.Set<String> installed = new java.util.HashSet<>();
        java.util.Set<String> processed = new java.util.HashSet<>();

        File[] existingFiles = modsDirectory.listFiles();
        if (existingFiles != null) {
            for (File file : existingFiles) {
                if (file.isFile()) installed.add(file.getName().toLowerCase());
            }
        }

        installModrinthVersion(
                modDetail.versionUrls[selectedVersion],
                modDetail.versionHashes[selectedVersion],
                installed, processed, modsDirectory);

        if (modDetail.dependencies != null
                && selectedVersion < modDetail.dependencies.length
                && modDetail.dependencies[selectedVersion] != null) {

            for (ModDetail.Dependencies dependency : modDetail.dependencies[selectedVersion]) {
                if (dependency == null || !"required".equals(dependency.dependency_type)) {
                    continue;
                }

                if (dependency.version_id == null || dependency.version_id.isEmpty()) {
                    throw new IOException("Required dependency has no exact version ID: "
                            + dependency.project_id);
                }

                if (processed.contains(dependency.version_id)) continue;
                processed.add(dependency.version_id);

                JsonObject dependencyVersion = mApiHandler.get(
                        "version/" + dependency.version_id, JsonObject.class);

                if (dependencyVersion == null || !dependencyVersion.has("files")) {
                    throw new IOException("Could not fetch required dependency: "
                            + dependency.project_id);
                }

                JsonArray files = dependencyVersion.getAsJsonArray("files");
                JsonObject selectedFile = null;

                for (JsonElement element : files) {
                    JsonObject candidate = element.getAsJsonObject();
                    String name = GsonJsonUtils.getStringSafe(candidate, "filename");

                    if (name != null && name.toLowerCase().endsWith(".jar")) {
                        if (candidate.has("primary")
                                && candidate.get("primary").getAsBoolean()) {
                            selectedFile = candidate;
                            break;
                        }
                        if (selectedFile == null) selectedFile = candidate;
                    }
                }

                if (selectedFile == null) {
                    throw new IOException("Dependency has no JAR file: "
                            + dependency.project_id);
                }

                JsonObject hashes = selectedFile.getAsJsonObject("hashes");
                String sha1 = hashes != null && hashes.has("sha1")
                        ? hashes.get("sha1").getAsString() : null;

                installModrinthVersion(
                        selectedFile.get("url").getAsString(),
                        sha1, installed, processed, modsDirectory);
            }
        }

        return null;
    }

    private void installModrinthVersion(
            String url, String sha1,
            java.util.Set<String> installed,
            java.util.Set<String> processed,
            File modsDirectory) throws IOException {

        String filename = Uri.parse(url).getLastPathSegment();

        if (filename == null || !filename.toLowerCase().endsWith(".jar")) {
            throw new IOException("Modrinth file is not a JAR");
        }

        if (installed.contains(filename.toLowerCase())) {
            return;
        }

        File destination = new File(modsDirectory, filename);
        ModDownloader downloader = new ModDownloader(modsDirectory);

        downloader.submitDownload(0, filename, sha1, url);
        downloader.awaitFinish(new DownloaderProgressWrapper(
                R.string.modpack_download_downloading_mods,
                ProgressLayout.INSTALL_MODPACK));

        if (!destination.exists()) {
            throw new IOException("Download failed: " + filename);
        }

        installed.add(filename.toLowerCase());
    }

    @Override
    public void handleInstallation(Context context, ModDetail modDetail, int selectedVersion) {
        ProgressLayout.setProgress(ProgressLayout.INSTALL_MODPACK, 0, R.string.global_waiting);

        PojavApplication.sExecutorService.execute(() -> {
            try {
                installMod(modDetail, selectedVersion);
                Tools.runOnUiThread(() ->
                        Toast.makeText(context, "Mod installed successfully!", Toast.LENGTH_LONG).show());
            } catch (IOException | RuntimeException e) {
                Tools.showErrorRemote(context, R.string.modpack_install_download_failed, e);
            }
        });
    }

    @Override
    public ModLoader importModpack(File modpackFile) throws IOException, NoSuchAlgorithmException {
        return ModpackInstaller.importModpack(modpackFile, Constants.SOURCE_MODRINTH, this::installMrpack);
    }

    private static ModLoader createInfo(ModrinthIndex modrinthIndex) {
        if(modrinthIndex == null) return null;
        Map<String, String> dependencies = modrinthIndex.dependencies;
        String mcVersion = dependencies.get("minecraft");
        if(mcVersion == null) return null;
        String modLoaderVersion;
        if((modLoaderVersion = dependencies.get("forge")) != null) {
            return new ModLoader(ModLoader.MOD_LOADER_FORGE, modLoaderVersion, mcVersion);
        }
        if((modLoaderVersion = dependencies.get("fabric-loader")) != null) {
            return new ModLoader(ModLoader.MOD_LOADER_FABRIC, modLoaderVersion, mcVersion);
        }
        if((modLoaderVersion = dependencies.get("quilt-loader")) != null) {
            return new ModLoader(ModLoader.MOD_LOADER_QUILT, modLoaderVersion, mcVersion);
        }
        if((modLoaderVersion = dependencies.get("neoforge")) != null) {
            return new ModLoader(ModLoader.MOD_LOADER_NEOFORGE, modLoaderVersion, mcVersion);
        }
        return null;
    }

    private ModLoader installMrpack(File mrpackFile, File instanceDestination) throws IOException {
        try (ZipFile modpackZipFile = new ZipFile(mrpackFile)){
            ModrinthIndex modrinthIndex = Tools.GLOBAL_GSON.fromJson(
                    Tools.read(ZipUtils.getEntryStream(modpackZipFile, "modrinth.index.json")),
                    ModrinthIndex.class);
            
            ModDownloader modDownloader = new ModDownloader(instanceDestination);
            for(ModrinthIndex.ModrinthIndexFile indexFile : modrinthIndex.files) {
                modDownloader.submitDownload(indexFile.fileSize, indexFile.path, indexFile.hashes.sha1, indexFile.downloads);
            }
            modDownloader.awaitFinish(new DownloaderProgressWrapper(R.string.modpack_download_downloading_mods, ProgressLayout.INSTALL_MODPACK));
            ProgressLayout.setProgress(ProgressLayout.INSTALL_MODPACK, 0, R.string.modpack_download_applying_overrides, 1, 2);
            ZipUtils.zipExtract(modpackZipFile, "overrides/", instanceDestination);
            ProgressLayout.setProgress(ProgressLayout.INSTALL_MODPACK, 50, R.string.modpack_download_applying_overrides, 2, 2);
            ZipUtils.zipExtract(modpackZipFile, "client-overrides/", instanceDestination);
            return createInfo(modrinthIndex);
        }
    }

    class ModrinthSearchResult extends SearchResult {
        int previousOffset;
    }
}
