-- Create a public bucket named `property-images` in Supabase Storage first.
-- Public makes image URLs viewable in the app; uploads remain controlled by this policy.
-- This starter policy allows app clients with the public publishable key to upload only
-- under the `properties/` prefix. Keep the bucket's image MIME and file-size limits enabled.

create policy "Allow property image uploads"
on storage.objects
for insert
to anon
with check (
    bucket_id = 'property-images'
    and (storage.foldername(name))[1] = 'properties'
);
