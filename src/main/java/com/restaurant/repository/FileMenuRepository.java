package com.restaurant.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import java.io.IOException;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FileMenuRepository implements MenuRepository {
  private final Path file;
  private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
  private final Map<String, MenuCategory> categories = new LinkedHashMap<>();
  private final Map<String, MenuItem> items = new LinkedHashMap<>();

  public FileMenuRepository() {
    this(Path.of("data", "menu.json"));
  }

  public FileMenuRepository(String directory) {
    this(Path.of(directory, "menu.json"));
  }

  public FileMenuRepository(Path directoryOrFile) {
    this.file = directoryOrFile.toString().endsWith(".json")
        ? directoryOrFile
        : directoryOrFile.resolve("menu.json");
    load();
  }

  @Override
  public void saveCategory(MenuCategory category) {
    if (category == null) {
      throw new IllegalArgumentException("category must not be null");
    }
    categories.put(category.getId(), category);
    for (MenuItem item : category.getItems()) {
      items.put(item.getId(), item);
    }
    write();
  }

  @Override
  public Optional<MenuCategory> findCategoryById(String id) {
    return Optional.ofNullable(categories.get(id));
  }

  @Override
  public List<MenuCategory> findAllCategories() {
    return List.copyOf(categories.values());
  }

  @Override
  public void deleteCategory(String id) {
    MenuCategory category = categories.remove(id);
    if (category != null) {
      for (MenuItem item : List.copyOf(category.getItems())) {
        category.removeItem(item);
        items.remove(item.getId());
      }
    }
    write();
  }

  @Override
  public void saveItem(MenuItem item) {
    if (item == null) {
      throw new IllegalArgumentException("item must not be null");
    }
    items.put(item.getId(), item);
    if (item.getCategory() != null) {
      item.getCategory().addItem(item);
      categories.put(item.getCategory().getId(), item.getCategory());
    }
    write();
  }

  @Override
  public Optional<MenuItem> findItemById(String id) {
    return Optional.ofNullable(items.get(id));
  }

  @Override
  public void deleteItem(String id) {
    MenuItem item = items.remove(id);
    if (item != null && item.getCategory() != null) {
      item.getCategory().removeItem(item);
    }
    write();
  }

  private void load() {
    if (!Files.exists(file)) {
      return;
    }
    try {
      String json = Files.readString(file, StandardCharsets.UTF_8);
      if (json.isBlank()) {
        return;
      }
      Type type = new TypeToken<List<CategoryRecord>>() { }.getType();
      List<CategoryRecord> records = gson.fromJson(json, type);
      if (records == null) {
        return;
      }
      Map<String, MenuCategory> loadedCategories = new LinkedHashMap<>();
      for (CategoryRecord record : records) {
        MenuCategory category = new MenuCategory(record.id, record.name);
        loadedCategories.put(category.getId(), category);
      }
      for (CategoryRecord record : records) {
        MenuCategory category = loadedCategories.get(record.id);
        for (ItemRecord itemRecord : record.items) {
          MenuItem item = new MenuItem(
              itemRecord.id, itemRecord.name, new BigDecimal(itemRecord.price), category);
          category.addItem(item);
          items.put(item.getId(), item);
        }
      }
      categories.putAll(loadedCategories);
    } catch (IOException | RuntimeException exception) {
      throw new IllegalStateException("Unable to load menu file " + file, exception);
    }
  }

  private void write() {
    List<CategoryRecord> records = new ArrayList<>();
    for (MenuCategory category : categories.values()) {
      List<ItemRecord> itemRecords = new ArrayList<>();
      for (MenuItem item : category.getItems()) {
        itemRecords.add(new ItemRecord(
            item.getId(), item.getName(), item.getPrice().toPlainString()));
      }
      records.add(new CategoryRecord(category.getId(), category.getName(), itemRecords));
    }
    try {
      Files.createDirectories(file.toAbsolutePath().getParent());
      Files.writeString(file, gson.toJson(records), StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new IllegalStateException("Unable to save menu file " + file, exception);
    }
  }

  private static class CategoryRecord {
    final String id;
    final String name;
    final List<ItemRecord> items;

    CategoryRecord(String id, String name, List<ItemRecord> items) {
      this.id = id;
      this.name = name;
      this.items = items;
    }
  }

  private static class ItemRecord {
    final String id;
    final String name;
    final String price;

    ItemRecord(String id, String name, String price) {
      this.id = id;
      this.name = name;
      this.price = price;
    }
  }
}
