package com.appsventory.digiapps.digitv.ipc;

interface ILiveTvService {
    /** JSON: {"error":String,"channels":[{id,name,logo,group,categories,now,start,end,next}]}; group is semicolon-separated and categories is a string array. */
    String getLiveTv(int limit);
}
