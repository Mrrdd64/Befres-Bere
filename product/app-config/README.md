# Product Configuration

This directory contains product-level configuration that belongs to a fork, not to
the reusable core.

Each product fork should define its own:
- application id and display name;
- branding and theme defaults;
- enabled module list;
- release versioning and signing configuration.

Do not place secrets, private API keys, signing files, or passwords in this directory.
The configuration format and build-time generation will be implemented in a later milestone.
