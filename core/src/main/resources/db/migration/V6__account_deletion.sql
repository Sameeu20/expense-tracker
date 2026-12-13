-- M5: deleting an account removes all of its data through ON DELETE CASCADE from users. A subcategory's
-- RESTRICT reference to its parent could fail that cascade depending on row order, so it cascades too.
-- The app itself never deletes categories (it archives them), so this changes nothing else.
ALTER TABLE categories DROP CONSTRAINT categories_parent_id_fkey;
ALTER TABLE categories ADD CONSTRAINT categories_parent_id_fkey
    FOREIGN KEY (parent_id) REFERENCES categories (id) ON DELETE CASCADE;
